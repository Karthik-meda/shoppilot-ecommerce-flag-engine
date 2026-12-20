package com.shoppilot.controller;

import com.shoppilot.http.HttpContext;
import com.shoppilot.http.SimpleHttpServer;
import com.shoppilot.middleware.AuthMiddleware;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.CartService;
import com.shoppilot.service.CartService.CartView;
import com.shoppilot.service.ValidationException;
import com.shoppilot.util.JsonUtil;

import java.io.IOException;
import java.util.Map;

public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    public void registerRoutes(SimpleHttpServer server) {
        server.get("/api/cart", this::getCart);
        server.post("/api/cart/items", this::addItem);
        server.put("/api/cart/items/{productId}", this::updateItemQuantity);
        server.delete("/api/cart/items/{productId}", this::removeItem);
    }

    private void getCart(HttpContext ctx) throws IOException {
        UserProfile customer = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        ctx.status(200).json(cartService.getCart(customer).toMap());
    }

    private void addItem(HttpContext ctx) throws IOException {
        UserProfile customer = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        Map<String, Object> body = ctx.bodyAsMap();
        int quantity = parseQuantity(body.get("quantity"));
        CartView updated = cartService.addItem(customer, JsonUtil.asString(body.get("productId")), quantity);
        ctx.status(200).json(updated.toMap());
    }

    private void updateItemQuantity(HttpContext ctx) throws IOException {
        UserProfile customer = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        Map<String, Object> body = ctx.bodyAsMap();
        int quantity = parseQuantity(body.get("quantity"));
        CartView updated = cartService.updateItemQuantity(customer, ctx.pathParam("productId"), quantity);
        ctx.status(200).json(updated.toMap());
    }

    private void removeItem(HttpContext ctx) throws IOException {
        UserProfile customer = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        CartView updated = cartService.removeItem(customer, ctx.pathParam("productId"));
        ctx.status(200).json(updated.toMap());
    }

    private static int parseQuantity(Object raw) {
        try {
            return JsonUtil.asInt(raw, 0);
        } catch (NumberFormatException e) {
            throw new ValidationException("Quantity must be a valid integer.");
        }
    }
}
