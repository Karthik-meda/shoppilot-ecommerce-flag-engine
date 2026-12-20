package com.shoppilot.controller;

import com.shoppilot.http.HttpContext;
import com.shoppilot.http.SimpleHttpServer;
import com.shoppilot.middleware.AuthMiddleware;
import com.shoppilot.model.Order;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.OrderService;
import com.shoppilot.util.JsonUtil;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    public void registerRoutes(SimpleHttpServer server) {
        server.post("/api/orders", this::placeOrder);
        server.get("/api/orders", this::listOwnOrders);
        server.get("/api/orders/{id}", this::getOrderById);
    }

    private void placeOrder(HttpContext ctx) throws IOException {
        UserProfile customer = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        Map<String, Object> body = ctx.optionalBodyAsMap();
        Order created = orderService.placeDemoOrder(customer, JsonUtil.asString(body.get("paymentMethod")));
        ctx.status(201).json(created.toMap());
    }

    private void listOwnOrders(HttpContext ctx) throws IOException {
        UserProfile customer = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        List<Order> orders = orderService.listOrdersForCustomer(customer);
        ctx.status(200).json(orders.stream().map(Order::toMap).toList());
    }

    private void getOrderById(HttpContext ctx) throws IOException {
        UserProfile requester = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        Order order = orderService.getOrderById(ctx.pathParam("id"), requester);
        ctx.status(200).json(order.toMap());
    }
}
