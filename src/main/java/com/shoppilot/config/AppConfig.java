package com.shoppilot.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.shoppilot.service.ConflictException;
import com.shoppilot.service.ForbiddenException;
import com.shoppilot.service.ResourceNotFoundException;
import com.shoppilot.service.UnauthorizedException;
import com.shoppilot.service.ValidationException;
import io.javalin.Javalin;
import io.javalin.http.BadRequestResponse;
import io.javalin.http.staticfiles.Location;
import io.javalin.json.JavalinJackson;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

/**
 * Central application configuration for server port, data directory, frontend assets, and auth settings.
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

    /**
     * Creates a shared Jackson ObjectMapper with consistent formatting.
     */
    public static ObjectMapper createObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }

    /**
     * Builds the Javalin server configured with static frontend serving and consistent JSON error handlers.
     */
    public Javalin createServer(ObjectMapper objectMapper) {
        Javalin app = Javalin.create(config -> {
            config.showJavalinBanner = false;
            config.jsonMapper(new JavalinJackson(objectMapper, false));

            if (Files.isDirectory(frontendDir)) {
                config.staticFiles.add(staticFiles -> {
                    staticFiles.hostedPath = "/";
                    staticFiles.directory = frontendDir.toAbsolutePath().toString();
                    staticFiles.location = Location.EXTERNAL;
                });
            } else {
                System.err.println("Warning: Frontend directory not found at " + frontendDir.toAbsolutePath());
            }
        });

        registerExceptionHandlers(app);
        return app;
    }

    private void registerExceptionHandlers(Javalin app) {
        app.exception(ValidationException.class, (e, ctx) ->
                ctx.status(400).json(Map.of("error", e.getMessage())));

        app.exception(UnauthorizedException.class, (e, ctx) ->
                ctx.status(401).json(Map.of("error", e.getMessage())));

        app.exception(ForbiddenException.class, (e, ctx) ->
                ctx.status(403).json(Map.of("error", e.getMessage())));

        app.exception(ResourceNotFoundException.class, (e, ctx) ->
                ctx.status(404).json(Map.of("error", e.getMessage())));

        app.exception(ConflictException.class, (e, ctx) ->
                ctx.status(409).json(Map.of("error", e.getMessage())));

        app.exception(BadRequestResponse.class, (e, ctx) ->
                ctx.status(400).json(Map.of("error", "Invalid JSON request body.")));

        app.exception(Exception.class, (e, ctx) -> {
            System.err.println("Unhandled server error on " + ctx.path() + ": " + e.getMessage());
            ctx.status(500).json(Map.of("error", "Internal server error."));
        });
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
            // Fall back to default port when environment variable is not a valid integer.
        }
        System.err.println("Warning: Invalid port value '" + rawPort + "'; falling back to " + DEFAULT_PORT);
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
            // Fall back to default value when environment variable is invalid.
        }
        return defaultValue;
    }
}
