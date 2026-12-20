package com.shoppilot.model;

import com.shoppilot.service.ValidationException;
import com.shoppilot.util.JsonUtil;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Represents a product quantity inside a customer's shopping cart.
 */
public class CartItem {

    private String productId;
    private int quantity;

    public CartItem(String productId, int quantity) {
        setProductId(productId);
        setQuantity(quantity);
    }

    public static CartItem fromMap(Map<String, Object> map) {
        return new CartItem(
                JsonUtil.asString(map.get("productId")),
                JsonUtil.asInt(map.get("quantity"), 0)
        );
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("productId", productId);
        map.put("quantity", quantity);
        return map;
    }

    public String getProductId() { return productId; }

    public void setProductId(String productId) {
        if (productId == null || productId.isBlank()) throw new ValidationException("Product ID is required.");
        this.productId = productId.trim();
    }

    public int getQuantity() { return quantity; }

    public void setQuantity(int quantity) {
        if (quantity <= 0) throw new ValidationException("Quantity must be at least 1.");
        this.quantity = quantity;
    }
}
