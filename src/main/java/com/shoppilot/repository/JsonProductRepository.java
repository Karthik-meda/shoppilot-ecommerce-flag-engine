package com.shoppilot.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.shoppilot.model.Product;
import com.shoppilot.util.JsonFileStore;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe in-memory product repository backed by a JSON file.
 */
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
        List<Product> loaded = fileStore.readList(filePath, new TypeReference<>() {});
        lock.writeLock().lock();
        try {
            productsById.clear();
            for (Product product : loaded) {
                if (product.getId() != null) {
                    productsById.put(product.getId(), product);
                }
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
            List<Product> available = new ArrayList<>();
            for (Product product : productsById.values()) {
                if (product.isAvailable()) {
                    available.add(product);
                }
            }
            return available;
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Optional<Product> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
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
            fileStore.writeList(filePath, new ArrayList<>(productsById.values()));
            return product;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public boolean deleteById(String id) {
        if (id == null || id.isBlank()) {
            return false;
        }
        lock.writeLock().lock();
        try {
            Product removed = productsById.remove(id.trim());
            if (removed == null) {
                return false;
            }
            fileStore.writeList(filePath, new ArrayList<>(productsById.values()));
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }
}
