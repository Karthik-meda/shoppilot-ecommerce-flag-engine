package com.shoppilot.model;

import com.shoppilot.util.JsonUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Snapshot of a purchased item inside an Order so later product edits do not alter past orders.
 */
public class OrderItem {

    private final String productId;
    private final String productName;
    private final BigDecimal unitPrice;
    private final int quantity;
    private final BigDecimal lineTotal;

    public OrderItem(String productId, String productName, BigDecimal unitPrice, int quantity) {
        this.productId = productId;
        this.productName = productName;
        this.unitPrice = unitPrice.setScale(2, RoundingMode.HALF_UP);
        this.quantity = quantity;
        this.lineTotal = this.unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
    }

    public static OrderItem fromMap(Map<String, Object> map) {
        return new OrderItem(
                JsonUtil.asString(map.get("productId")),
                JsonUtil.asString(map.get("productName")),
                JsonUtil.asBigDecimal(map.get("unitPrice")),
                JsonUtil.asInt(map.get("quantity"), 1)
        );
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("productId", productId);
        map.put("productName", productName);
        map.put("unitPrice", unitPrice);
        map.put("quantity", quantity);
        map.put("lineTotal", lineTotal);
        return map;
    }

    public String getProductId() { return productId; }
    public String getProductName() { return productName; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
    public BigDecimal getLineTotal() { return lineTotal; }
}
