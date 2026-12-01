package com.example.statsportal;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * "Stats Portal": a tiny web app for collecting statistical datasets, used as the
 * system under test. It uses only the JDK, so the tests can start it in-process.
 *
 * Web pages:  GET /login, POST /login, GET /datasets, POST /datasets, POST /logout
 * REST API:   GET /api/health, POST /api/auth, GET /api/datasets,
 *             GET /api/datasets/{id}, POST /api/datasets (needs a Bearer token)
 */
public final class StatsPortalApp {

    private static final String SESSION_COOKIE = "SESSION";

    private final HttpServer server;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final String username;
    private final String password;
    private final DatasetStore store = DatasetStore.withSampleData();
    private final Map<String, String> sessions = new ConcurrentHashMap<>();
    private final Set<String> apiTokens = ConcurrentHashMap.newKeySet();

    /** Port 0 picks any free port, which is what the tests use. */
    public StatsPortalApp(int port, String username, String password) throws IOException {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Username and password must be set");
        }
        this.username = username;
        this.password = password;
        this.server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        this.server.createContext("/", this::handle);
        this.server.setExecutor(executor);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
        executor.shutdownNow();
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Run the app on its own: reads APP_USER / APP_PASSWORD from .env or the environment. */
    public static void main(String[] args) throws IOException {
        Map<String, String> config = loadConfig();
        String user = config.get("APP_USER");
        String pass = config.get("APP_PASSWORD");
        if (user == null || pass == null) {
            System.err.println("Set APP_USER and APP_PASSWORD in a .env file or as environment variables.");
            System.exit(1);
        }
        int port = Integer.parseInt(config.getOrDefault("PORT", "8080"));
        StatsPortalApp app = new StatsPortalApp(port, user, pass);
        app.start();
        System.out.println("Stats Portal running at " + app.baseUrl() + "/login  (Ctrl+C to stop)");
    }

    // ---------------------------------------------------------------- routing

    private void handle(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath();
            if (path.startsWith("/api/")) {
                handleApi(ex, method, path);
                return;
            }
            switch (method + " " + path) {
                case "GET /" -> redirect(ex, "/login");
                case "GET /login" -> sendHtml(ex, 200, Html.loginPage(null, ""));
                case "POST /login" -> login(ex);
                case "GET /datasets" -> showDatasets(ex);
                case "POST /datasets" -> addDatasetFromForm(ex);
                case "POST /logout" -> logout(ex);
                default -> sendHtml(ex, 404, Html.notFoundPage());
            }
        } catch (Exception e) {
            e.printStackTrace();
            send(ex, 500, "text/plain; charset=utf-8", "Internal server error");
        } finally {
            ex.close();
        }
    }

    private void handleApi(HttpExchange ex, String method, String path) throws IOException {
        if (path.equals("/api/health") && method.equals("GET")) {
            sendJson(ex, 200, "{\"status\":\"UP\"}");
        } else if (path.equals("/api/auth") && method.equals("POST")) {
            apiAuth(ex);
        } else if (path.equals("/api/datasets") && method.equals("GET")) {
            String body = store.all().stream().map(Dataset::toJson).collect(Collectors.joining(",", "[", "]"));
            sendJson(ex, 200, body);
        } else if (path.equals("/api/datasets") && method.equals("POST")) {
            apiCreateDataset(ex);
        } else if (path.startsWith("/api/datasets/") && method.equals("GET")) {
            Integer id = parseInt(path.substring("/api/datasets/".length()));
            Optional<Dataset> dataset = id == null ? Optional.empty() : store.find(id);
            if (dataset.isPresent()) {
                sendJson(ex, 200, dataset.get().toJson());
            } else {
                sendJson(ex, 404, error("Dataset not found"));
            }
        } else {
            sendJson(ex, 404, error("Not found"));
        }
    }

    // ------------------------------------------------------------- web pages

    private void login(HttpExchange ex) throws IOException {
        Map<String, String> form = readForm(ex);
        String user = form.getOrDefault("username", "");
        if (credentialsMatch(user, form.getOrDefault("password", ""))) {
            String sessionId = UUID.randomUUID().toString();
            sessions.put(sessionId, user);
            ex.getResponseHeaders().add("Set-Cookie",
                    SESSION_COOKIE + "=" + sessionId + "; Path=/; HttpOnly; SameSite=Lax");
            redirect(ex, "/datasets");
        } else {
            sendHtml(ex, 401, Html.loginPage("Invalid username or password", user));
        }
    }

    private void showDatasets(HttpExchange ex) throws IOException {
        Optional<String> user = currentUser(ex);
        if (user.isEmpty()) {
            redirect(ex, "/login");
            return;
        }
        String success = null;
        Map<String, String> query = parseUrlEncoded(ex.getRequestURI().getRawQuery());
        Integer createdId = parseInt(query.get("created"));
        if (createdId != null) {
            success = store.find(createdId).map(d -> "Dataset \"" + d.name() + "\" added").orElse(null);
        }
        sendHtml(ex, 200, Html.datasetsPage(user.get(), store.all(), success, List.of(), Map.of()));
    }

    private void addDatasetFromForm(HttpExchange ex) throws IOException {
        Optional<String> user = currentUser(ex);
        if (user.isEmpty()) {
            redirect(ex, "/login");
            return;
        }
        Map<String, String> form = readForm(ex);
        List<String> errors = DatasetValidator.validate(
                form.get("name"), form.get("regionCode"), form.get("year"), form.get("value"));
        if (!errors.isEmpty()) {
            sendHtml(ex, 400, Html.datasetsPage(user.get(), store.all(), null, errors, form));
            return;
        }
        Dataset created = store.add(form.get("name").trim(), form.get("regionCode").trim(),
                DatasetValidator.parseYear(form.get("year")), DatasetValidator.parseValue(form.get("value")));
        redirect(ex, "/datasets?created=" + created.id());
    }

    private void logout(HttpExchange ex) throws IOException {
        readCookie(ex, SESSION_COOKIE).ifPresent(sessions::remove);
        ex.getResponseHeaders().add("Set-Cookie", SESSION_COOKIE + "=; Path=/; Max-Age=0");
        redirect(ex, "/login");
    }

    // -------------------------------------------------------------- REST API

    private void apiAuth(HttpExchange ex) throws IOException {
        Map<String, Object> body;
        try {
            body = Json.parseFlatObject(readBody(ex));
        } catch (IllegalArgumentException e) {
            sendJson(ex, 400, error("Request body must be a JSON object: " + e.getMessage()));
            return;
        }
        if (credentialsMatch(asText(body.get("username")), asText(body.get("password")))) {
            String token = UUID.randomUUID().toString();
            apiTokens.add(token);
            sendJson(ex, 200, "{\"token\":" + Json.quote(token) + "}");
        } else {
            sendJson(ex, 401, error("Invalid credentials"));
        }
    }

    private void apiCreateDataset(HttpExchange ex) throws IOException {
        String auth = ex.getRequestHeaders().getFirst("Authorization");
        if (auth == null || !auth.startsWith("Bearer ") || !apiTokens.contains(auth.substring(7).trim())) {
            sendJson(ex, 401, error("Missing or invalid token"));
            return;
        }
        Map<String, Object> body;
        try {
            body = Json.parseFlatObject(readBody(ex));
        } catch (IllegalArgumentException e) {
            sendJson(ex, 400, error("Request body must be a JSON object: " + e.getMessage()));
            return;
        }
        String name = asText(body.get("name"));
        String region = asText(body.get("regionCode"));
        String year = asText(body.get("year"));
        String value = asText(body.get("value"));

        List<String> errors = DatasetValidator.validate(name, region, year, value);
        if (!errors.isEmpty()) {
            String list = errors.stream().map(Json::quote).collect(Collectors.joining(",", "[", "]"));
            sendJson(ex, 400, "{\"errors\":" + list + "}");
            return;
        }
        Dataset created = store.add(name.trim(), region.trim(),
                DatasetValidator.parseYear(year), DatasetValidator.parseValue(value));
        ex.getResponseHeaders().add("Location", "/api/datasets/" + created.id());
        sendJson(ex, 201, created.toJson());
    }

    // --------------------------------------------------------------- helpers

    private boolean credentialsMatch(String user, String pass) {
        // Constant-time comparison, so response timing doesn't leak how much matched
        boolean userOk = MessageDigest.isEqual(
                username.getBytes(StandardCharsets.UTF_8), String.valueOf(user).getBytes(StandardCharsets.UTF_8));
        boolean passOk = MessageDigest.isEqual(
                password.getBytes(StandardCharsets.UTF_8), String.valueOf(pass).getBytes(StandardCharsets.UTF_8));
        return userOk && passOk;
    }

    private Optional<String> currentUser(HttpExchange ex) {
        return readCookie(ex, SESSION_COOKIE).map(sessions::get);
    }

    private static Optional<String> readCookie(HttpExchange ex, String name) {
        List<String> headers = ex.getRequestHeaders().getOrDefault("Cookie", List.of());
        for (String header : headers) {
            for (String part : header.split(";")) {
                String[] kv = part.trim().split("=", 2);
                if (kv.length == 2 && kv[0].equals(name) && !kv[1].isEmpty()) {
                    return Optional.of(kv[1]);
                }
            }
        }
        return Optional.empty();
    }

    private static Integer parseInt(String value) {
        try {
            return value == null ? null : Integer.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String asText(Object value) {
        return value == null ? null : value.toString();
    }

    private static String error(String message) {
        return "{\"error\":" + Json.quote(message) + "}";
    }

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Map<String, String> readForm(HttpExchange ex) throws IOException {
        return parseUrlEncoded(readBody(ex));
    }

    private static Map<String, String> parseUrlEncoded(String raw) {
        Map<String, String> result = new HashMap<>();
        if (raw == null || raw.isEmpty()) {
            return result;
        }
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            String key = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String value = kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            result.put(key, value);
        }
        return result;
    }

    private static void redirect(HttpExchange ex, String location) throws IOException {
        ex.getResponseHeaders().add("Location", location);
        ex.sendResponseHeaders(303, -1);
    }

    private static void sendHtml(HttpExchange ex, int status, String html) throws IOException {
        send(ex, status, "text/html; charset=utf-8", html);
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        send(ex, status, "application/json; charset=utf-8", json);
    }

    private static void send(HttpExchange ex, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    /** Values from a local .env file, overridden by real environment variables. */
    private static Map<String, String> loadConfig() throws IOException {
        Map<String, String> config = new HashMap<>();
        Path envFile = Path.of(".env");
        if (Files.exists(envFile)) {
            for (String line : Files.readAllLines(envFile, StandardCharsets.UTF_8)) {
                String trimmed = line.trim();
                int eq = trimmed.indexOf('=');
                if (trimmed.isEmpty() || trimmed.startsWith("#") || eq < 1) {
                    continue;
                }
                String value = trimmed.substring(eq + 1).trim();
                if (value.length() >= 2 && (value.startsWith("\"") && value.endsWith("\"")
                        || value.startsWith("'") && value.endsWith("'"))) {
                    value = value.substring(1, value.length() - 1);
                }
                config.put(trimmed.substring(0, eq).trim(), value);
            }
        }
        config.putAll(System.getenv());
        return config;
    }
}
