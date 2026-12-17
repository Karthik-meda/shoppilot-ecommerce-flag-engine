package com.shoppilot.repository;

import com.shoppilot.model.Product;

import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for storing and querying products.
 */
public interface ProductRepository {

    List<Product> findAll();

    List<Product> findAvailable();

    Optional<Product> findById(String id);

    Product save(Product product);

    boolean deleteById(String id);
}
