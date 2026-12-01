package com.example.statsportal.api;

import com.example.statsportal.support.BaseApiTest;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.options.RequestOptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("api")
class DatasetsApiTest extends BaseApiTest {

    @Test
    @DisplayName("API 1: health endpoint reports UP")
    void healthEndpointReportsUp() {
        APIResponse response = api.get("/api/health");

        assertEquals(200, response.status());
        assertEquals("UP", json(response).get("status").getAsString());
    }

    @Test
    @DisplayName("API 2: dataset list returns items with all required fields")
    void listDatasetsReturnsItemsWithRequiredFields() {
        APIResponse response = api.get("/api/datasets");

        assertEquals(200, response.status());
        JsonArray items = JsonParser.parseString(response.text()).getAsJsonArray();
        assertTrue(items.size() >= 3, "Expected the 3 sample datasets, got " + items.size());
        for (JsonElement item : items) {
            JsonObject dataset = item.getAsJsonObject();
            for (String field : List.of("id", "name", "regionCode", "year", "value")) {
                assertTrue(dataset.has(field), "Missing '" + field + "' in " + dataset);
            }
        }
    }

    @Test
    @DisplayName("API 3: authorised user creates a dataset and can read it back")
    void createDatasetAndReadItBack() {
        String name = "API dataset " + UUID.randomUUID().toString().substring(0, 8);

        APIResponse created = api.post("/api/datasets", RequestOptions.create()
                .setHeader("Authorization", "Bearer " + token())
                .setData(Map.of("name", name, "regionCode", "PL22", "year", 2025, "value", 12.5)));

        assertEquals(201, created.status(), created.text());
        int id = json(created).get("id").getAsInt();
        assertEquals("/api/datasets/" + id, created.headers().get("location"));

        APIResponse fetched = api.get("/api/datasets/" + id);
        assertEquals(200, fetched.status());
        JsonObject dataset = json(fetched);
        assertAll(
                () -> assertEquals(name, dataset.get("name").getAsString()),
                () -> assertEquals("PL22", dataset.get("regionCode").getAsString()),
                () -> assertEquals(2025, dataset.get("year").getAsInt()),
                () -> assertEquals(12.5, dataset.get("value").getAsDouble(), 0.0001));
    }

    @Test
    @DisplayName("API 4: invalid region and year are rejected with 400 and clear errors")
    void invalidDatasetIsRejected() {
        APIResponse response = api.post("/api/datasets", RequestOptions.create()
                .setHeader("Authorization", "Bearer " + token())
                .setData(Map.of("name", "Bad dataset", "regionCode", "XX99", "year", 1990, "value", 10)));

        assertEquals(400, response.status());
        String errors = json(response).get("errors").toString();
        assertAll(
                () -> assertTrue(errors.contains("Region code must be one of"), errors),
                () -> assertTrue(errors.contains("Year must be between"), errors));
    }

    @Test
    @DisplayName("API 5: creating a dataset without a token returns 401")
    void createWithoutTokenIsUnauthorized() {
        APIResponse response = api.post("/api/datasets", RequestOptions.create()
                .setData(Map.of("name", "No token", "regionCode", "PL", "year", 2025, "value", 1)));

        assertEquals(401, response.status());
        assertEquals("Missing or invalid token", json(response).get("error").getAsString());
    }
}
