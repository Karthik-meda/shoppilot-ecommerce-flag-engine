package com.shoppilot.controller;

import com.shoppilot.middleware.AuthMiddleware;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.CartService;
import com.shoppilot.service.CartService.AddCartItemRequest;
import com.shoppilot.service.CartService.CartView;
import com.shoppilot.service.CartService.UpdateCartQuantityRequest;
import com.shoppilot.service.ValidationException;
import io.javalin.Javalin;
import io.javalin.http.Context;

/**
 * REST endpoints for the authenticated customer's shopping cart.
 */
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    public void registerRoutes(Javalin app) {
        app.get("/api/cart", this::getCart);
        app.post("/api/cart/items", this::addItem);
        app.put("/api/cart/items/{productId}", this::updateItemQuantity);
        app.delete("/api/cart/items/{productId}", this::removeItem);
    }

    private void getCart(Context ctx) {
        UserProfile customer = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        ctx.status(200).json(cartService.getCart(customer));
    }

    private void addItem(Context ctx) {
        if (ctx.body().isBlank()) {
            throw new ValidationException("Request body is required.");
        }
        UserProfile customer = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        AddCartItemRequest request = ctx.bodyAsClass(AddCartItemRequest.class);
        CartView updated = cartService.addItem(customer, request);
        ctx.status(200).json(updated);
    }

    private void updateItemQuantity(Context ctx) {
        if (ctx.body().isBlank()) {
            throw new ValidationException("Request body is required.");
        }
        UserProfile customer = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        String productId = ctx.pathParam("productId");
        UpdateCartQuantityRequest request = ctx.bodyAsClass(UpdateCartQuantityRequest.class);
        CartView updated = cartService.updateItemQuantity(customer, productId, request);
        ctx.status(200).json(updated);
    }

    private void removeItem(Context ctx) {
        UserProfile customer = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        String productId = ctx.pathParam("productId");
        CartView updated = cartService.removeItem(customer, productId);
        ctx.status(200).json(updated);
    }
}
