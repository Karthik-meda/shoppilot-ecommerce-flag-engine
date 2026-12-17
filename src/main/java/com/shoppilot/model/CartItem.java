package com.shoppilot.model;

import com.shoppilot.service.ValidationException;

/**
 * Represents a single product quantity inside a customer's shopping cart.
 */
public class CartItem {

    private String productId;
    private int quantity;

    /** Default constructor required for Jackson deserialization. */
    public CartItem() {
    }

    public CartItem(String productId, int quantity) {
        setProductId(productId);
        setQuantity(quantity);
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        if (productId == null || productId.isBlank()) {
            throw new ValidationException("Product ID is required.");
        }
        this.productId = productId.trim();
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        if (quantity <= 0) {
            throw new ValidationException("Quantity must be at least 1.");
        }
        this.quantity = quantity;
    }
}
