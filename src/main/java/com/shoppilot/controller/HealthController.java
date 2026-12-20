package com.shoppilot.controller;

import com.shoppilot.http.HttpContext;
import com.shoppilot.http.SimpleHttpServer;

import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

public class HealthController {

    private final int port;

    public HealthController(int port) {
        this.port = port;
    }

    public void registerRoutes(SimpleHttpServer server) {
        server.get("/health", this::getHealth);
    }

    private void getHealth(HttpContext ctx) throws IOException {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", "UP");
        response.put("service", "ShopPilot");
        response.put("port", port);
        response.put("timestamp", Instant.now().toString());
        ctx.status(200).json(response);
    }
}
