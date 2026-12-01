package com.example.statsportal.support;

import io.github.cdimascio.dotenv.Dotenv;

/**
 * One place to read settings and secrets.
 * Locally: values come from a git-ignored .env file in the project root.
 * In GitHub Actions: values come from repository secrets, passed in as environment variables.
 * Real environment variables win over .env values.
 */
public final class Config {

    private static final Dotenv ENV = Dotenv.configure().ignoreIfMissing().load();

    private Config() {
    }

    /** A required value. Fails fast with a clear message if it is missing. */
    public static String get(String key) {
        String value = ENV.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required variable " + key
                    + ". Set it in .env locally, or as a repository secret in GitHub"
                    + " (Settings > Secrets and variables > Actions).");
        }
        return value;
    }

    public static String getOrDefault(String key, String defaultValue) {
        String value = ENV.get(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
