package com.shoppilot;

import com.shoppilot.config.AppConfig;
import com.shoppilot.controller.HealthController;
import io.javalin.Javalin;

/**
 * Application entry point for the ShopPilot backend server.
 */
public class Main {

    public static void main(String[] args) {
        AppConfig config = new AppConfig();
        Javalin app = config.createServer();

        HealthController healthController = new HealthController(config.getPort());
        healthController.registerRoutes(app);

        app.start(config.getPort());

        System.out.println("ShopPilot server started on http://localhost:" + config.getPort());
        System.out.println("Health check available at http://localhost:" + config.getPort() + "/health");
    }
}
