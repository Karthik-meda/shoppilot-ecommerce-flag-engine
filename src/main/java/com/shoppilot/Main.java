package com.shoppilot;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoppilot.config.AppConfig;
import com.shoppilot.controller.AdminController;
import com.shoppilot.controller.AuthController;
import com.shoppilot.controller.CartController;
import com.shoppilot.controller.FeatureController;
import com.shoppilot.controller.HealthController;
import com.shoppilot.controller.OrderController;
import com.shoppilot.controller.ProductController;
import com.shoppilot.middleware.AuthMiddleware;
import com.shoppilot.repository.AuditLogRepository;
import com.shoppilot.repository.CartRepository;
import com.shoppilot.repository.FeatureFlagRepository;
import com.shoppilot.repository.JsonAuditLogRepository;
import com.shoppilot.repository.JsonCartRepository;
import com.shoppilot.repository.JsonFeatureFlagRepository;
import com.shoppilot.repository.JsonOrderRepository;
import com.shoppilot.repository.JsonProductRepository;
import com.shoppilot.repository.JsonSessionRepository;
import com.shoppilot.repository.JsonUserRepository;
import com.shoppilot.repository.OrderRepository;
import com.shoppilot.repository.ProductRepository;
import com.shoppilot.repository.SessionRepository;
import com.shoppilot.repository.UserRepository;
import com.shoppilot.rules.FeatureEvaluator;
import com.shoppilot.service.AuthService;
import com.shoppilot.service.CartService;
import com.shoppilot.service.FeatureFlagService;
import com.shoppilot.service.OrderService;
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
        UserRepository userRepository = new JsonUserRepository(config.getDataDir(), fileStore);
        SessionRepository sessionRepository = new JsonSessionRepository(config.getDataDir(), fileStore);
        CartRepository cartRepository = new JsonCartRepository(config.getDataDir(), fileStore);
        OrderRepository orderRepository = new JsonOrderRepository(config.getDataDir(), fileStore);
        FeatureFlagRepository flagRepository = new JsonFeatureFlagRepository(config.getDataDir(), fileStore);
        AuditLogRepository auditLogRepository = new JsonAuditLogRepository(config.getDataDir(), fileStore);

        FeatureEvaluator featureEvaluator = new FeatureEvaluator();
        FeatureFlagService featureFlagService = new FeatureFlagService(
                flagRepository, featureEvaluator, auditLogRepository
        );
        featureFlagService.ensureDefaultFlags();

        ProductService productService = new ProductService(productRepository, orderRepository);
        AuthService authService = new AuthService(userRepository, sessionRepository, config.getSessionTtl());
        authService.ensureDefaultAdmin(config.getDefaultAdminId(), config.getDefaultAdminPassword());
        CartService cartService = new CartService(cartRepository, productRepository, featureFlagService);
        OrderService orderService = new OrderService(
                orderRepository, cartRepository, productRepository, cartService, featureFlagService
        );

        AuthMiddleware authMiddleware = new AuthMiddleware(authService);
        Javalin app = config.createServer(objectMapper);

        app.before(authMiddleware::resolveSession);
        app.before("/api/auth/me", authMiddleware::requireAuthenticated);
        app.before("/api/auth/logout", authMiddleware::requireAuthenticated);
        app.before("/api/cart", authMiddleware::requireCustomer);
        app.before("/api/cart/*", authMiddleware::requireCustomer);
        app.before("/api/orders", authMiddleware::requireCustomer);
        app.before("/api/orders/*", authMiddleware::requireAuthenticated);
        app.before("/api/admin/*", authMiddleware::requireAdmin);

        new HealthController(config.getPort()).registerRoutes(app);
        new AuthController(authService, config.getSessionTtl()).registerRoutes(app);
        new ProductController(productService).registerRoutes(app);
        new CartController(cartService).registerRoutes(app);
        new OrderController(orderService).registerRoutes(app);
        new FeatureController(featureFlagService, cartService).registerRoutes(app);
        new AdminController(featureFlagService, auditLogRepository, productRepository, orderRepository)
                .registerRoutes(app);

        app.start(config.getPort());

        System.out.println("ShopPilot server started on http://localhost:" + config.getPort());
        System.out.println("Data directory: " + config.getDataDir().toAbsolutePath());
    }
}
