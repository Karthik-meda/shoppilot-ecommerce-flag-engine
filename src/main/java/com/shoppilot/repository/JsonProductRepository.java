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

public class JsonProductRepository implements ProductRepository {

    private final Path filePath;
    private final JsonFileStore fileStore;
    private final Map<String, Product> productsById = new LinkedHashMap<>();
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public JsonProductRepository(Path dataDir, JsonFileStore fileStore) {
        this.filePath = dataDir.resolve("products.json");
        this.fileStore = fileStore;
        loadFromDisk();
    }

    private void loadFromDisk() {
        List<Map<String, Object>> raw = fileStore.readList(filePath);
        lock.writeLock().lock();
        try {
            productsById.clear();
            for (Map<String, Object> item : raw) {
                Product p = Product.fromMap(item);
                productsById.put(p.getId(), p);
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public List<Product> findAll() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(productsById.values());
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public List<Product> findAvailable() {
        lock.readLock().lock();
        try {
            return productsById.values().stream().filter(Product::isAvailable).toList();
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Optional<Product> findById(String id) {
        if (id == null || id.isBlank()) return Optional.empty();
        lock.readLock().lock();
        try {
            return Optional.ofNullable(productsById.get(id.trim()));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Product save(Product product) {
        lock.writeLock().lock();
        try {
            productsById.put(product.getId(), product);
            fileStore.writeList(filePath, productsById.values().stream().map(Product::toMap).toList());
            return product;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public boolean deleteById(String id) {
        if (id == null || id.isBlank()) return false;
        lock.writeLock().lock();
        try {
            if (productsById.remove(id.trim()) == null) return false;
            fileStore.writeList(filePath, productsById.values().stream().map(Product::toMap).toList());
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }
}
