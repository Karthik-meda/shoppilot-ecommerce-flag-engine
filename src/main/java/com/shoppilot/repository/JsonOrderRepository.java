package com.shoppilot.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.shoppilot.model.Order;
import com.shoppilot.model.OrderItem;
import com.shoppilot.util.JsonFileStore;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe order repository backed by data/orders.json.
 */
public class JsonOrderRepository implements OrderRepository {

    private final Path filePath;
    private final JsonFileStore fileStore;
    private final Map<String, Order> ordersById = new LinkedHashMap<>();
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public JsonOrderRepository(Path dataDir, JsonFileStore fileStore) {
        this.filePath = dataDir.resolve("orders.json");
        this.fileStore = fileStore;
        loadFromDisk();
    }

    private void loadFromDisk() {
        List<Order> loaded = fileStore.readList(filePath, new TypeReference<>() {});
        lock.writeLock().lock();
        try {
            ordersById.clear();
            for (Order order : loaded) {
                if (order.getId() != null) {
                    ordersById.put(order.getId(), order);
                }
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Order save(Order order) {
        lock.writeLock().lock();
        try {
            ordersById.put(order.getId(), order);
            fileStore.writeList(filePath, new ArrayList<>(ordersById.values()));
            return order;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Optional<Order> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        lock.readLock().lock();
        try {
            return Optional.ofNullable(ordersById.get(id.trim()));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public List<Order> findByCustomerId(String customerId) {
        if (customerId == null || customerId.isBlank()) {
            return List.of();
        }
        lock.readLock().lock();
        try {
            List<Order> result = new ArrayList<>();
            for (Order order : ordersById.values()) {
                if (customerId.equals(order.getCustomerId())) {
                    result.add(order);
                }
            }
            Collections.reverse(result);
            return result;
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public List<Order> findAll() {
        lock.readLock().lock();
        try {
            List<Order> result = new ArrayList<>(ordersById.values());
            Collections.reverse(result);
            return result;
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public boolean existsOrderWithProduct(String productId) {
        if (productId == null || productId.isBlank()) {
            return false;
        }
        lock.readLock().lock();
        try {
            for (Order order : ordersById.values()) {
                for (OrderItem item : order.getItems()) {
                    if (productId.equals(item.getProductId())) {
                        return true;
                    }
                }
            }
            return false;
        } finally {
            lock.readLock().unlock();
        }
    }
}
