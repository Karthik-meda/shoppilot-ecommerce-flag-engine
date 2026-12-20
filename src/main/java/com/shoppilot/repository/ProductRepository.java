package com.shoppilot.repository;

import com.shoppilot.model.Product;
import com.shoppilot.util.JsonFileStore;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public interface ProductRepository {
    List<Product> findAll();
    List<Product> findAvailable();
    Optional<Product> findById(String id);
    Product save(Product product);
    boolean deleteById(String id);
}
