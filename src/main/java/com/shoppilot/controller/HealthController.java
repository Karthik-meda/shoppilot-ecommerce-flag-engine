package com.shoppilot.controller;

import io.javalin.Javalin;
import io.javalin.http.Context;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handles system health-check requests so clients and developers can verify the backend is running.
 */
public class HealthController {

    private final int port;

    public HealthController(int port) {
        this.port = port;
    }

    public void registerRoutes(Javalin app) {
        app.get("/health", this::getHealth);
    }

    private void getHealth(Context ctx) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", "UP");
        response.put("service", "ShopPilot");
        response.put("port", port);
        response.put("timestamp", Instant.now().toString());
        ctx.status(200).json(response);
    }
}
