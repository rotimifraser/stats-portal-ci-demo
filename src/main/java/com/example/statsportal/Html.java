package com.example.statsportal;

import java.util.List;
import java.util.Map;

/** Server-rendered pages. Every value from users is HTML-escaped. */
final class Html {

    private static final String STYLE = """
            * { box-sizing: border-box; }
            body { font-family: system-ui, sans-serif; margin: 0; background: #f5f6f8; color: #1d2330; }
            .topbar { display: flex; gap: 16px; align-items: center; justify-content: space-between;
                      padding: 12px 24px; background: #1d2330; color: #fff; }
            .topbar form { margin: 0; }
            main { max-width: 880px; margin: 32px auto; padding: 0 16px; }
            .card { max-width: 380px; background: #fff; padding: 28px; border-radius: 8px;
                    box-shadow: 0 1px 3px rgba(0,0,0,.1); }
            label { display: block; margin: 14px 0 4px; font-weight: 600; }
            input, select { width: 100%; padding: 8px; border: 1px solid #c4c9d4; border-radius: 4px; font: inherit; }
            button { margin-top: 18px; padding: 9px 16px; border: 0; border-radius: 4px;
                     background: #2554c7; color: #fff; font: inherit; cursor: pointer; }
            button.link { margin: 0; background: transparent; text-decoration: underline; }
            table { width: 100%; border-collapse: collapse; background: #fff; }
            th, td { text-align: left; padding: 8px 10px; border-bottom: 1px solid #e3e6ec; }
            .muted { color: #5b6475; }
            .error { background: #fdecec; color: #8a1c1c; padding: 10px 12px; border-radius: 4px; margin: 12px 0; }
            .success { background: #e8f6ec; color: #1d6b34; padding: 10px 12px; border-radius: 4px; margin: 12px 0; }
            .form-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 0 16px; max-width: 560px; }
            """;

    private Html() {
    }

    static String loginPage(String error, String username) {
        String errorBlock = error == null ? "" : "<div role=\"alert\" class=\"error\">" + esc(error) + "</div>";
        return page("Sign in - Stats Portal", """
                <main>
                  <div class="card">
                    <h1>Stats Portal</h1>
                    <p class="muted">Sign in to manage statistical datasets.</p>
                    %s
                    <form method="post" action="/login">
                      <label for="username">Username</label>
                      <input id="username" name="username" autocomplete="username" value="%s">
                      <label for="password">Password</label>
                      <input id="password" name="password" type="password" autocomplete="current-password">
                      <button type="submit">Sign in</button>
                    </form>
                  </div>
                </main>
                """.formatted(errorBlock, esc(username)));
    }

    static String datasetsPage(String user, List<Dataset> datasets, String successMessage,
                               List<String> errors, Map<String, String> form) {
        StringBuilder rows = new StringBuilder();
        for (Dataset d : datasets) {
            rows.append("<tr><td>").append(d.id())
                .append("</td><td>").append(esc(d.name()))
                .append("</td><td>").append(esc(d.regionCode()))
                .append("</td><td>").append(d.year())
                .append("</td><td>").append(d.formattedValue())
                .append("</td></tr>\n");
        }

        String success = successMessage == null ? ""
                : "<div role=\"status\" class=\"success\">" + esc(successMessage) + "</div>";

        StringBuilder errorBlock = new StringBuilder();
        if (!errors.isEmpty()) {
            errorBlock.append("<div role=\"alert\" class=\"error\"><ul>");
            errors.forEach(e -> errorBlock.append("<li>").append(esc(e)).append("</li>"));
            errorBlock.append("</ul></div>");
        }

        StringBuilder regionOptions = new StringBuilder();
        String selectedRegion = form.getOrDefault("regionCode", "");
        for (String code : DatasetValidator.REGION_CODES) {
            regionOptions.append("<option value=\"").append(code).append('"')
                .append(code.equals(selectedRegion) ? " selected" : "")
                .append('>').append(code).append("</option>");
        }

        return page("Datasets - Stats Portal", """
                <header class="topbar">
                  <strong>Stats Portal</strong>
                  <span>Signed in as <strong data-testid="current-user">%s</strong></span>
                  <form method="post" action="/logout"><button type="submit" class="link">Sign out</button></form>
                </header>
                <main>
                  <h1>Datasets</h1>
                  %s
                  <table data-testid="datasets-table">
                    <thead><tr><th>ID</th><th>Name</th><th>Region</th><th>Year</th><th>Value</th></tr></thead>
                    <tbody>
                    %s
                    </tbody>
                  </table>

                  <h2>Add dataset</h2>
                  %s
                  <form method="post" action="/datasets" class="form-grid">
                    <div><label for="name">Name</label>
                      <input id="name" name="name" value="%s"></div>
                    <div><label for="regionCode">Region</label>
                      <select id="regionCode" name="regionCode">%s</select></div>
                    <div><label for="year">Year</label>
                      <input id="year" name="year" type="number" value="%s"></div>
                    <div><label for="value">Value</label>
                      <input id="value" name="value" inputmode="decimal" value="%s"></div>
                    <div><button type="submit">Add dataset</button></div>
                  </form>
                </main>
                """.formatted(
                esc(user), success, rows, errorBlock,
                esc(form.getOrDefault("name", "")), regionOptions,
                esc(form.getOrDefault("year", "")), esc(form.getOrDefault("value", ""))));
    }

    static String notFoundPage() {
        return page("Not found - Stats Portal", "<main><h1>Page not found</h1><p><a href=\"/login\">Go to sign in</a></p></main>");
    }

    private static String page(String title, String body) {
        return "<!DOCTYPE html>\n<html lang=\"en\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<title>" + esc(title) + "</title><style>" + STYLE + "</style></head><body>"
                + body + "</body></html>";
    }

    static String esc(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
