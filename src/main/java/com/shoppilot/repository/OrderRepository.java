package com.shoppilot.repository;

import com.shoppilot.model.Order;

import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for customer demo orders.
 */
public interface OrderRepository {

    Order save(Order order);

    Optional<Order> findById(String id);

    List<Order> findByCustomerId(String customerId);

    List<Order> findAll();

    boolean existsOrderWithProduct(String productId);
}
