package com.shoppilot.model;

import com.shoppilot.enums.OrderStatus;
import com.shoppilot.util.JsonUtil;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Persisted demo customer order with backend-calculated totals.
 */
public class Order {

    private final String id;
    private final String customerId;
    private final List<OrderItem> items;
    private final BigDecimal subtotal;
    private final BigDecimal deliveryFee;
    private final BigDecimal discount;
    private final BigDecimal total;
    private final String paymentMethod;
    private final OrderStatus status;
    private final String createdAt;

    public Order(
            String id,
            String customerId,
            List<OrderItem> items,
            BigDecimal subtotal,
            BigDecimal deliveryFee,
            BigDecimal discount,
            BigDecimal total,
            String paymentMethod,
            OrderStatus status,
            String createdAt
    ) {
        this.id = id;
        this.customerId = customerId;
        this.items = new ArrayList<>(items);
        this.subtotal = subtotal;
        this.deliveryFee = deliveryFee;
        this.discount = discount;
        this.total = total;
        this.paymentMethod = paymentMethod;
        this.status = status;
        this.createdAt = createdAt;
    }

    @SuppressWarnings("unchecked")
    public static Order fromMap(Map<String, Object> map) {
        List<OrderItem> parsedItems = new ArrayList<>();
        Object rawItems = map.get("items");
        if (rawItems instanceof List<?> list) {
            for (Object entry : list) {
                if (entry instanceof Map<?, ?> itemMap) {
                    parsedItems.add(OrderItem.fromMap((Map<String, Object>) itemMap));
                }
            }
        }
        String rawStatus = JsonUtil.asString(map.get("status"));
        OrderStatus status = rawStatus == null ? OrderStatus.PLACED : OrderStatus.valueOf(rawStatus.trim());
        return new Order(
                JsonUtil.asString(map.get("id")),
                JsonUtil.asString(map.get("customerId")),
                parsedItems,
                JsonUtil.asBigDecimal(map.get("subtotal")),
                JsonUtil.asBigDecimal(map.get("deliveryFee")),
                JsonUtil.asBigDecimal(map.get("discount")),
                JsonUtil.asBigDecimal(map.get("total")),
                JsonUtil.asString(map.get("paymentMethod")),
                status,
                JsonUtil.asString(map.get("createdAt"))
        );
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("customerId", customerId);
        map.put("items", items.stream().map(OrderItem::toMap).toList());
        map.put("subtotal", subtotal);
        map.put("deliveryFee", deliveryFee);
        map.put("discount", discount);
        map.put("total", total);
        map.put("paymentMethod", paymentMethod);
        map.put("status", status.name());
        map.put("createdAt", createdAt);
        return map;
    }

    public String getId() { return id; }
    public String getCustomerId() { return customerId; }
    public List<OrderItem> getItems() { return new ArrayList<>(items); }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getDeliveryFee() { return deliveryFee; }
    public BigDecimal getDiscount() { return discount; }
    public BigDecimal getTotal() { return total; }
    public String getPaymentMethod() { return paymentMethod; }
    public OrderStatus getStatus() { return status; }
    public String getCreatedAt() { return createdAt; }
}
