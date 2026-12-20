import express from "express";
import { UserRole } from "../enums/constants.js";
import { SESSION_COOKIE_NAME } from "../middleware/authMiddleware.js";
import { ValidationError } from "../utils/errors.js";

/**
 * Registers all ShopPilot REST routes onto an Express application.
 */
export function registerApiRoutes(app, {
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
}) {
    // Health
    app.get("/health", (_req, res) => {
        res.status(200).json({
            status: "UP",
            service: "ShopPilot",
            port: config.port,
            timestamp: new Date().toISOString()
        });
    });

    // Authentication
    const authRouter = express.Router();
    authRouter.post("/register", (req, res) => {
        requireBody(req);
        const created = authService.registerCustomer(req.body);
        res.status(201).json(created);
    });
    authRouter.post("/login", (req, res) => {
        requireBody(req);
        const { session, user } = authService.login(req.body);
        const isHttps = req.secure || req.headers["x-forwarded-proto"] === "https";
        res.cookie(SESSION_COOKIE_NAME, session.sessionId, {
            httpOnly: true,
            sameSite: "lax",
            secure: Boolean(isHttps),
            maxAge: config.sessionTtlMs,
            path: "/"
        });
        res.status(200).json(user);
    });
    authRouter.post("/logout", authMiddleware.requireAuthenticated, (req, res) => {
        authService.logout(req.sessionId);
        res.clearCookie(SESSION_COOKIE_NAME, { path: "/" });
        res.status(200).json({ message: "Logged out successfully." });
    });
    authRouter.get("/me", authMiddleware.requireAuthenticated, (req, res) => {
        res.status(200).json(req.currentUser);
    });
    app.use("/api/auth", authRouter);

    // Public Products & Search
    const searchHandler = (req, res) => {
        const products = productService.searchAvailableProducts({
            query: req.query.q,
            category: req.query.category,
            minPrice: parseOptionalNumber(req.query.minPrice, "minPrice"),
            maxPrice: parseOptionalNumber(req.query.maxPrice, "maxPrice"),
            sort: req.query.sort
        });
        res.status(200).json(products);
    };
    app.get("/api/products/search", searchHandler);
    app.get("/api/products", searchHandler);
    app.get("/api/products/:id", (req, res) => {
        res.status(200).json(productService.getProductById(req.params.id));
    });

    // Customer Cart
    const cartRouter = express.Router();
    cartRouter.use(authMiddleware.requireCustomer);
    cartRouter.get("/", (req, res) => {
        res.status(200).json(cartService.getCart(req.currentUser));
    });
    cartRouter.post("/items", (req, res) => {
        requireBody(req);
        res.status(200).json(cartService.addItem(req.currentUser, req.body));
    });
    cartRouter.put("/items/:productId", (req, res) => {
        requireBody(req);
        res.status(200).json(cartService.updateItemQuantity(req.currentUser, req.params.productId, req.body));
    });
    cartRouter.delete("/items/:productId", (req, res) => {
        res.status(200).json(cartService.removeItem(req.currentUser, req.params.productId));
    });
    app.use("/api/cart", cartRouter);

    // Orders
    app.post("/api/orders", authMiddleware.requireCustomer, (req, res) => {
        const created = orderService.placeDemoOrder(req.currentUser, req.body);
        res.status(201).json(created);
    });
    app.get("/api/orders", authMiddleware.requireCustomer, (req, res) => {
        res.status(200).json(orderService.listOrdersForCustomer(req.currentUser));
    });
    app.get("/api/orders/:id", authMiddleware.requireAuthenticated, (req, res) => {
        res.status(200).json(orderService.getOrderById(req.params.id, req.currentUser));
    });

    // Customer Feature Flag Evaluation (trusted context only)
    app.get("/api/features/:key/evaluate", (req, res) => {
        let subtotal = 0;
        if (req.currentUser?.role === UserRole.CUSTOMER) {
            subtotal = cartService.getCart(req.currentUser).subtotal;
        }
        res.status(200).json(featureFlagService.evaluateForUser(req.params.key, req.currentUser, subtotal));
    });

    // Admin Routes
    const adminRouter = express.Router();
    adminRouter.use(authMiddleware.requireAdmin);

    adminRouter.get("/dashboard", (_req, res) => {
        const products = productRepository.findAll();
        const availableProducts = products.filter((p) => p.available).length;
        const orders = orderRepository.findAllNewestFirst();
        const flags = featureFlagService.listAllFlags();
        const enabledFlags = flags.filter((f) => f.enabled).length;

        res.status(200).json({
            totalProducts: products.length,
            availableProducts,
            totalOrders: orders.length,
            configuredFlags: flags.length,
            enabledFlags,
            recentOrders: orders.slice(0, 5)
        });
    });

    adminRouter.get("/products", (_req, res) => {
        res.status(200).json(productService.listAllProducts());
    });
    adminRouter.post("/products", (req, res) => {
        requireBody(req);
        res.status(201).json(productService.createProduct(req.body));
    });
    adminRouter.put("/products/:id", (req, res) => {
        requireBody(req);
        res.status(200).json(productService.updateProduct(req.params.id, req.body));
    });
    adminRouter.delete("/products/:id", (req, res) => {
        const deactivateOnly = String(req.query.deactivate).toLowerCase() === "true";
        res.status(200).json(productService.deleteOrDeactivateProduct(req.params.id, deactivateOnly));
    });

    adminRouter.get("/flags", (_req, res) => {
        res.status(200).json(featureFlagService.listAllFlags());
    });
    adminRouter.post("/flags", (req, res) => {
        requireBody(req);
        res.status(201).json(featureFlagService.createFlag(req.body, req.currentUser));
    });
    adminRouter.put("/flags/:id", (req, res) => {
        requireBody(req);
        res.status(200).json(featureFlagService.updateFlag(req.params.id, req.body, req.currentUser));
    });
    adminRouter.post("/flags/:key/preview", (req, res) => {
        res.status(200).json(featureFlagService.previewFlag(req.params.key, req.body));
    });

    adminRouter.get("/audit-logs", (_req, res) => {
        res.status(200).json(auditLogRepository.findAllNewestFirst());
    });

    app.use("/api/admin", adminRouter);
}

function requireBody(req) {
    if (!req.body || Object.keys(req.body).length === 0) {
        throw new ValidationError("Request body is required.");
    }
}

function parseOptionalNumber(raw, fieldName) {
    if (raw === undefined || raw === null || String(raw).trim() === "") return null;
    const num = Number(String(raw).trim());
    if (Number.isNaN(num)) {
        throw new ValidationError(`Invalid numeric value for ${fieldName}.`);
    }
    return num;
}
