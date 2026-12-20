package com.shoppilot.controller;

import com.shoppilot.http.HttpContext;
import com.shoppilot.http.SimpleHttpServer;
import com.shoppilot.middleware.AuthMiddleware;
import com.shoppilot.model.AuditLog;
import com.shoppilot.model.Order;
import com.shoppilot.model.Product;
import com.shoppilot.model.RuleConfig;
import com.shoppilot.repository.AuditLogRepository;
import com.shoppilot.repository.OrderRepository;
import com.shoppilot.repository.ProductRepository;
import com.shoppilot.rules.FeatureEvaluator.EvaluationResult;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.FeatureFlagService;
import com.shoppilot.service.FeatureFlagService.FlagView;
import com.shoppilot.util.JsonUtil;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AdminController {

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

    public void registerRoutes(SimpleHttpServer server) {
        server.get("/api/admin/dashboard", this::getDashboardSummary);
        server.get("/api/admin/flags", this::listFlags);
        server.post("/api/admin/flags", this::createFlag);
        server.put("/api/admin/flags/{id}", this::updateFlag);
        server.post("/api/admin/flags/{key}/preview", this::previewFlag);
        server.get("/api/admin/audit-logs", this::listAuditLogs);
    }

    private void getDashboardSummary(HttpContext ctx) throws IOException {
        List<Product> products = productRepository.findAll();
        int availableProducts = (int) products.stream().filter(Product::isAvailable).count();
        List<Order> orders = orderRepository.findAll();
        List<FlagView> flags = featureFlagService.listAllFlags();
        int enabledFlags = (int) flags.stream().filter(FlagView::enabled).count();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalProducts", products.size());
        summary.put("availableProducts", availableProducts);
        summary.put("totalOrders", orders.size());
        summary.put("configuredFlags", flags.size());
        summary.put("enabledFlags", enabledFlags);
        summary.put("recentOrders", orders.stream().limit(5).map(Order::toMap).toList());
        ctx.status(200).json(summary);
    }

    private void listFlags(HttpContext ctx) throws IOException {
        ctx.status(200).json(featureFlagService.listAllFlags().stream().map(FlagView::toMap).toList());
    }

    @SuppressWarnings("unchecked")
    private void createFlag(HttpContext ctx) throws IOException {
        UserProfile actor = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        Map<String, Object> body = ctx.bodyAsMap();
        RuleConfig ruleConfig = body.get("ruleConfig") instanceof Map<?, ?> rcMap
                ? RuleConfig.fromMap((Map<String, Object>) rcMap)
                : null;
        FlagView created = featureFlagService.createFlag(
                JsonUtil.asString(body.get("key")),
                JsonUtil.asString(body.get("name")),
                JsonUtil.asString(body.get("description")),
                body.containsKey("enabled") && body.get("enabled") != null
                        ? JsonUtil.asBoolean(body.get("enabled"), true)
                        : null,
                ruleConfig,
                actor
        );
        ctx.status(201).json(created.toMap());
    }

    @SuppressWarnings("unchecked")
    private void updateFlag(HttpContext ctx) throws IOException {
        UserProfile actor = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        Map<String, Object> body = ctx.bodyAsMap();
        RuleConfig ruleConfig = body.get("ruleConfig") instanceof Map<?, ?> rcMap
                ? RuleConfig.fromMap((Map<String, Object>) rcMap)
                : null;
        FlagView updated = featureFlagService.updateFlag(
                ctx.pathParam("id"),
                JsonUtil.asString(body.get("name")),
                JsonUtil.asString(body.get("description")),
                body.containsKey("enabled") && body.get("enabled") != null
                        ? JsonUtil.asBoolean(body.get("enabled"), true)
                        : null,
                ruleConfig,
                actor
        );
        ctx.status(200).json(updated.toMap());
    }

    private void previewFlag(HttpContext ctx) throws IOException {
        Map<String, Object> body = ctx.optionalBodyAsMap();
        BigDecimal orderAmount = JsonUtil.asBigDecimal(body.get("orderAmount"));
        EvaluationResult result = featureFlagService.previewFlag(
                ctx.pathParam("key"),
                JsonUtil.asString(body.get("customerId")),
                JsonUtil.asString(body.get("membershipType")),
                orderAmount,
                JsonUtil.asString(body.get("city"))
        );
        ctx.status(200).json(result.toMap());
    }

    private void listAuditLogs(HttpContext ctx) throws IOException {
        List<AuditLog> logs = auditLogRepository.findAll();
        ctx.status(200).json(logs.stream().map(AuditLog::toMap).toList());
    }
}
