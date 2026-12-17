package com.shoppilot.repository;

import com.shoppilot.model.CartItem;

import java.util.List;

/**
 * Persistence contract for customer shopping carts.
 */
public interface CartRepository {

    List<CartItem> findByCustomerId(String customerId);

    void saveCart(String customerId, List<CartItem> items);

    void clearCart(String customerId);
}
