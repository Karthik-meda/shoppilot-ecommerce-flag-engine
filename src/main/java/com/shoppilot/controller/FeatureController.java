package com.shoppilot.controller;

import com.shoppilot.enums.UserRole;
import com.shoppilot.http.HttpContext;
import com.shoppilot.http.SimpleHttpServer;
import com.shoppilot.middleware.AuthMiddleware;
import com.shoppilot.rules.FeatureEvaluator.EvaluationResult;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.CartService;
import com.shoppilot.service.FeatureFlagService;

import java.io.IOException;
import java.math.BigDecimal;

public class FeatureController {

    private final FeatureFlagService featureFlagService;
    private final CartService cartService;

    public FeatureController(FeatureFlagService featureFlagService, CartService cartService) {
        this.featureFlagService = featureFlagService;
        this.cartService = cartService;
    }

    public void registerRoutes(SimpleHttpServer server) {
        server.get("/api/features/{key}/evaluate", this::evaluateFeature);
    }

    private void evaluateFeature(HttpContext ctx) throws IOException {
        UserProfile currentUser = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        BigDecimal cartSubtotal = BigDecimal.ZERO;
        if (currentUser != null && currentUser.role() == UserRole.CUSTOMER) {
            cartSubtotal = cartService.getCart(currentUser).subtotal();
        }
        EvaluationResult result = featureFlagService.evaluateForUser(
                ctx.pathParam("key"),
                currentUser,
                cartSubtotal
        );
        ctx.status(200).json(result.toMap());
    }
}
