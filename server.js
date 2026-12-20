import express from "express";
import fs from "node:fs";
import path from "node:path";
import { pathToFileURL } from "node:url";
import { AppConfig } from "./src/config/appConfig.js";
import { registerApiRoutes } from "./src/controllers/routes.js";
import { createAuthMiddleware } from "./src/middleware/authMiddleware.js";
import { AuditLogRepository } from "./src/repositories/AuditLogRepository.js";
import { CartRepository } from "./src/repositories/CartRepository.js";
import { FeatureFlagRepository } from "./src/repositories/FeatureFlagRepository.js";
import { OrderRepository } from "./src/repositories/OrderRepository.js";
import { ProductRepository } from "./src/repositories/ProductRepository.js";
import { SessionRepository } from "./src/repositories/SessionRepository.js";
import { UserRepository } from "./src/repositories/UserRepository.js";
import { FeatureEvaluator } from "./src/rules/FeatureEvaluator.js";
import { AuthService } from "./src/services/AuthService.js";
import { CartService } from "./src/services/CartService.js";
import { FeatureFlagService } from "./src/services/FeatureFlagService.js";
import { OrderService } from "./src/services/OrderService.js";
import { ProductService } from "./src/services/ProductService.js";
import { AppError } from "./src/utils/errors.js";
import { JsonStore } from "./src/utils/jsonStore.js";

/**
 * Builds and wires the Express application (kept separate so tests can import it if needed).
 */
export function createApp(config = new AppConfig()) {
    const jsonStore = new JsonStore();

    const productRepository = new ProductRepository(config.dataDir, jsonStore);
    const userRepository = new UserRepository(config.dataDir, jsonStore);
    const sessionRepository = new SessionRepository(config.dataDir, jsonStore);
    const cartRepository = new CartRepository(config.dataDir, jsonStore);
    const orderRepository = new OrderRepository(config.dataDir, jsonStore);
    const flagRepository = new FeatureFlagRepository(config.dataDir, jsonStore);
    const auditLogRepository = new AuditLogRepository(config.dataDir, jsonStore);

    const evaluator = new FeatureEvaluator();
    const featureFlagService = new FeatureFlagService(flagRepository, evaluator, auditLogRepository);
    featureFlagService.ensureDefaultFlags();

    const authService = new AuthService(userRepository, sessionRepository, config.sessionTtlMs);
    authService.ensureDefaultAdmin(config.defaultAdminId, config.defaultAdminPassword);

    const productService = new ProductService(productRepository, orderRepository);
    const cartService = new CartService(cartRepository, productRepository, featureFlagService);
    const orderService = new OrderService(
        orderRepository, cartRepository, productRepository, cartService, featureFlagService
    );

    const authMiddleware = createAuthMiddleware(authService);
    const app = express();

    app.use(express.json());
    app.use(authMiddleware.resolveSession);

    if (fs.existsSync(config.frontendDir)) {
        app.use(express.static(config.frontendDir));
    } else {
        console.warn(`Warning: Frontend directory not found at ${config.frontendDir}`);
    }

    registerApiRoutes(app, {
        config,
        authMiddleware,
        authService,
        productService,
        cartService,
        orderService,
        featureFlagService,
        auditLogRepository,
        productRepository,
        orderRepository
    });

    // Consistent JSON error handling for domain errors and invalid JSON bodies.
    app.use((err, req, res, _next) => {
        if (err instanceof AppError) {
            return res.status(err.statusCode).json({ error: err.message });
        }
        if (err instanceof SyntaxError && err.status === 400 && "body" in err) {
            return res.status(400).json({ error: "Invalid JSON request body." });
        }
        console.error(`Unhandled server error on ${req.path}:`, err);
        return res.status(500).json({ error: "Internal server error." });
    });

    return app;
}

if (process.argv[1] && import.meta.url === pathToFileURL(path.resolve(process.argv[1])).href) {
    const config = new AppConfig();
    const app = createApp(config);
    app.listen(config.port, () => {
        console.log(`ShopPilot server started on http://localhost:${config.port}`);
        console.log(`Data directory: ${config.dataDir}`);
    });
}
