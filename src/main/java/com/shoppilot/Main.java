package com.shoppilot;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoppilot.config.AppConfig;
import com.shoppilot.controller.HealthController;
import com.shoppilot.controller.ProductController;
import com.shoppilot.repository.JsonProductRepository;
import com.shoppilot.repository.ProductRepository;
import com.shoppilot.service.ProductService;
import com.shoppilot.util.JsonFileStore;
import io.javalin.Javalin;

/**
 * Application entry point for the ShopPilot backend server.
 */
public class Main {

    public static void main(String[] args) {
        AppConfig config = new AppConfig();
        ObjectMapper objectMapper = AppConfig.createObjectMapper();
        JsonFileStore fileStore = new JsonFileStore(objectMapper);

        ProductRepository productRepository = new JsonProductRepository(config.getDataDir(), fileStore);
        ProductService productService = new ProductService(productRepository);

        Javalin app = config.createServer(objectMapper);

        new HealthController(config.getPort()).registerRoutes(app);
        new ProductController(productService).registerRoutes(app);

        app.start(config.getPort());

        System.out.println("ShopPilot server started on http://localhost:" + config.getPort());
        System.out.println("Data directory: " + config.getDataDir().toAbsolutePath());
    }
}
