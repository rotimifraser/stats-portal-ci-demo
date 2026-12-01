package com.example.statsportal.support;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.microsoft.playwright.APIRequest;
import com.microsoft.playwright.APIRequestContext;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.RequestOptions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Shared setup for API tests: a Playwright request context pointed at the app. No browser needed. */
public abstract class BaseApiTest {

    protected static Playwright playwright;
    protected static APIRequestContext api;

    @BeforeAll
    static void createApiContext() {
        playwright = Playwright.create();
        api = playwright.request().newContext(
                new APIRequest.NewContextOptions().setBaseURL(TestServer.baseUrl()));
    }

    @AfterAll
    static void disposeApiContext() {
        if (api != null) {
            api.dispose();
        }
        if (playwright != null) {
            playwright.close();
        }
    }

    /** Logs in through the API with the credentials from Config and returns a Bearer token. */
    protected static String token() {
        APIResponse response = api.post("/api/auth", RequestOptions.create().setData(Map.of(
                "username", Config.get("APP_USER"),
                "password", Config.get("APP_PASSWORD"))));
        assertEquals(200, response.status(), "API login failed: " + response.text());
        return json(response).get("token").getAsString();
    }

    protected static JsonObject json(APIResponse response) {
        return JsonParser.parseString(response.text()).getAsJsonObject();
    }
}
