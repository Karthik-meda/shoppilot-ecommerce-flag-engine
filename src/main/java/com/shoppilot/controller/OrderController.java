package com.shoppilot.controller;

import com.shoppilot.middleware.AuthMiddleware;
import com.shoppilot.model.Order;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.OrderService;
import io.javalin.Javalin;
import io.javalin.http.Context;

import java.util.List;

/**
 * REST endpoints for placing demo orders and viewing order history.
 */
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    public void registerRoutes(Javalin app) {
        app.post("/api/orders", this::placeOrder);
        app.get("/api/orders", this::listOwnOrders);
        app.get("/api/orders/{id}", this::getOrderById);
    }

    private void placeOrder(Context ctx) {
        UserProfile customer = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        Order created = orderService.placeDemoOrder(customer);
        ctx.status(201).json(created);
    }

    private void listOwnOrders(Context ctx) {
        UserProfile customer = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        List<Order> orders = orderService.listOrdersForCustomer(customer);
        ctx.status(200).json(orders);
    }

    private void getOrderById(Context ctx) {
        UserProfile requester = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        String id = ctx.pathParam("id");
        Order order = orderService.getOrderById(id, requester);
        ctx.status(200).json(order);
    }
}
