package com.example.statsportal.support;

import com.example.statsportal.StatsPortalApp;

import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * Gives the tests a base URL. By default it starts the Stats Portal app once, in-process,
 * on a free port. Set BASE_URL to run the same tests against an app deployed elsewhere.
 */
public final class TestServer {

    private static String baseUrl;

    private TestServer() {
    }

    public static synchronized String baseUrl() {
        if (baseUrl == null) {
            String external = Config.getOrDefault("BASE_URL", null);
            baseUrl = external != null ? external.replaceAll("/+$", "") : startEmbeddedApp();
        }
        return baseUrl;
    }

    private static String startEmbeddedApp() {
        try {
            StatsPortalApp app = new StatsPortalApp(0, Config.get("APP_USER"), Config.get("APP_PASSWORD"));
            app.start();
            Runtime.getRuntime().addShutdownHook(new Thread(app::stop));
            return app.baseUrl();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not start the Stats Portal app", e);
        }
    }
}
