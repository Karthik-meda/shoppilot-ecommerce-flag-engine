package com.shoppilot.config;

import java.nio.file.Path;
import java.time.Duration;

/**
 * Central application configuration loaded from environment variables with safe local defaults.
 */
public class AppConfig {

    private static final int DEFAULT_PORT = 7070;
    private static final String DEFAULT_DATA_DIR = "data";
    private static final String DEFAULT_FRONTEND_DIR = "frontend";
    private static final String DEFAULT_ADMIN_ID = "admin@shoppilot.local";
    private static final String DEFAULT_ADMIN_PASSWORD = "Admin@123";
    private static final long DEFAULT_SESSION_TTL_MINUTES = 1440L;

    private final int port;
    private final Path dataDir;
    private final Path frontendDir;
    private final String defaultAdminId;
    private final String defaultAdminPassword;
    private final Duration sessionTtl;

    public AppConfig() {
        this.port = resolvePort();
        this.dataDir = Path.of(resolveSetting("SHOPPILOT_DATA_DIR", DEFAULT_DATA_DIR));
        this.frontendDir = Path.of(resolveSetting("SHOPPILOT_FRONTEND_DIR", DEFAULT_FRONTEND_DIR));
        this.defaultAdminId = resolveSetting("SHOPPILOT_ADMIN_ID", DEFAULT_ADMIN_ID);
        this.defaultAdminPassword = resolveSetting("SHOPPILOT_ADMIN_PASSWORD", DEFAULT_ADMIN_PASSWORD);
        this.sessionTtl = Duration.ofMinutes(resolvePositiveLong("SHOPPILOT_SESSION_TTL_MINUTES", DEFAULT_SESSION_TTL_MINUTES));
    }

    public int getPort() {
        return port;
    }

    public Path getDataDir() {
        return dataDir;
    }

    public Path getFrontendDir() {
        return frontendDir;
    }

    public String getDefaultAdminId() {
        return defaultAdminId;
    }

    public String getDefaultAdminPassword() {
        return defaultAdminPassword;
    }

    public Duration getSessionTtl() {
        return sessionTtl;
    }

    private static int resolvePort() {
        String rawPort = System.getenv("SHOPPILOT_PORT");
        if (rawPort == null || rawPort.isBlank()) {
            rawPort = System.getenv("PORT");
        }
        if (rawPort == null || rawPort.isBlank()) {
            return DEFAULT_PORT;
        }
        try {
            int parsed = Integer.parseInt(rawPort.trim());
            if (parsed >= 1 && parsed <= 65535) {
                return parsed;
            }
        } catch (NumberFormatException ignored) {
            // Fall back to default port when environment variable is invalid.
        }
        return DEFAULT_PORT;
    }

    private static String resolveSetting(String envKey, String defaultValue) {
        String value = System.getenv(envKey);
        return (value == null || value.isBlank()) ? defaultValue : value.trim();
    }

    private static long resolvePositiveLong(String envKey, long defaultValue) {
        String raw = System.getenv(envKey);
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        try {
            long parsed = Long.parseLong(raw.trim());
            if (parsed > 0) {
                return parsed;
            }
        } catch (NumberFormatException ignored) {
            // Fall back to default value when invalid.
        }
        return defaultValue;
    }
}
