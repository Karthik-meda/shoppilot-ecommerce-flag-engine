package com.shoppilot.controller;

import com.shoppilot.middleware.AuthMiddleware;
import com.shoppilot.model.AuditLog;
import com.shoppilot.model.Order;
import com.shoppilot.model.Product;
import com.shoppilot.repository.AuditLogRepository;
import com.shoppilot.repository.OrderRepository;
import com.shoppilot.repository.ProductRepository;
import com.shoppilot.rules.FeatureEvaluator.EvaluationResult;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.FeatureFlagService;
import com.shoppilot.service.FeatureFlagService.FlagRequest;
import com.shoppilot.service.FeatureFlagService.FlagView;
import com.shoppilot.service.FeatureFlagService.PreviewRequest;
import com.shoppilot.service.ValidationException;
import io.javalin.Javalin;
import io.javalin.http.Context;

import java.util.List;

/**
 * Admin REST endpoints for dashboard metrics, feature flag CRUD, rule preview, and audit logs.
 */
public class AdminController {

    /** Live dashboard summary derived directly from persisted repositories. */
    public record DashboardSummary(
            int totalProducts,
            int availableProducts,
            int totalOrders,
            int configuredFlags,
            int enabledFlags,
            List<Order> recentOrders
    ) {
    }

    private final FeatureFlagService featureFlagService;
    private final AuditLogRepository auditLogRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    public AdminController(
            FeatureFlagService featureFlagService,
            AuditLogRepository auditLogRepository,
            ProductRepository productRepository,
            OrderRepository orderRepository
    ) {
        this.featureFlagService = featureFlagService;
        this.auditLogRepository = auditLogRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
    }

    public void registerRoutes(Javalin app) {
        app.get("/api/admin/dashboard", this::getDashboardSummary);
        app.get("/api/admin/flags", this::listFlags);
        app.post("/api/admin/flags", this::createFlag);
        app.put("/api/admin/flags/{id}", this::updateFlag);
        app.post("/api/admin/flags/{key}/preview", this::previewFlag);
        app.get("/api/admin/audit-logs", this::listAuditLogs);
    }

    private void getDashboardSummary(Context ctx) {
        List<Product> products = productRepository.findAll();
        int availableProducts = (int) products.stream().filter(Product::isAvailable).count();
        List<Order> orders = orderRepository.findAll();
        List<FlagView> flags = featureFlagService.listAllFlags();
        int enabledFlags = (int) flags.stream().filter(FlagView::enabled).count();

        List<Order> recentOrders = orders.stream().limit(5).toList();
        ctx.status(200).json(new DashboardSummary(
                products.size(),
                availableProducts,
                orders.size(),
                flags.size(),
                enabledFlags,
                recentOrders
        ));
    }

    private void listFlags(Context ctx) {
        ctx.status(200).json(featureFlagService.listAllFlags());
    }

    private void createFlag(Context ctx) {
        if (ctx.body().isBlank()) {
            throw new ValidationException("Request body is required.");
        }
        UserProfile actor = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        FlagRequest request = ctx.bodyAsClass(FlagRequest.class);
        FlagView created = featureFlagService.createFlag(request, actor);
        ctx.status(201).json(created);
    }

    private void updateFlag(Context ctx) {
        if (ctx.body().isBlank()) {
            throw new ValidationException("Request body is required.");
        }
        UserProfile actor = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        String id = ctx.pathParam("id");
        FlagRequest request = ctx.bodyAsClass(FlagRequest.class);
        FlagView updated = featureFlagService.updateFlag(id, request, actor);
        ctx.status(200).json(updated);
    }

    private void previewFlag(Context ctx) {
        String key = ctx.pathParam("key");
        PreviewRequest request = ctx.body().isBlank() ? null : ctx.bodyAsClass(PreviewRequest.class);
        EvaluationResult result = featureFlagService.previewFlag(key, request);
        ctx.status(200).json(result);
    }

    private void listAuditLogs(Context ctx) {
        List<AuditLog> logs = auditLogRepository.findAll();
        ctx.status(200).json(logs);
    }
}
