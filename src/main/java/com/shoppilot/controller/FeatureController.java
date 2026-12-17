package com.shoppilot.controller;

import com.shoppilot.enums.UserRole;
import com.shoppilot.middleware.AuthMiddleware;
import com.shoppilot.rules.FeatureEvaluator.EvaluationResult;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.CartService;
import com.shoppilot.service.FeatureFlagService;
import io.javalin.Javalin;
import io.javalin.http.Context;

import java.math.BigDecimal;

/**
 * Customer-facing feature evaluation endpoint deriving all context attributes strictly on the server.
 */
public class FeatureController {

    private final FeatureFlagService featureFlagService;
    private final CartService cartService;

    public FeatureController(FeatureFlagService featureFlagService, CartService cartService) {
        this.featureFlagService = featureFlagService;
        this.cartService = cartService;
    }

    public void registerRoutes(Javalin app) {
        app.get("/api/features/{key}/evaluate", this::evaluateFeature);
    }

    private void evaluateFeature(Context ctx) {
        String key = ctx.pathParam("key");
        UserProfile currentUser = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);

        BigDecimal cartSubtotal = BigDecimal.ZERO;
        if (currentUser != null && currentUser.role() == UserRole.CUSTOMER) {
            cartSubtotal = cartService.getCart(currentUser).subtotal();
        }

        EvaluationResult result = featureFlagService.evaluateForUser(key, currentUser, cartSubtotal);
        ctx.status(200).json(result);
    }
}
