package com.shoppilot.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.shoppilot.model.CartItem;
import com.shoppilot.util.JsonFileStore;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe per-customer cart repository backed by data/carts.json.
 */
public class JsonCartRepository implements CartRepository {

    /** Internal JSON record pairing a customer ID with their cart items. */
    public static class StoredCart {
        private String customerId;
        private List<CartItem> items = new ArrayList<>();

        public StoredCart() {
        }

        public StoredCart(String customerId, List<CartItem> items) {
            this.customerId = customerId;
            this.items = new ArrayList<>(items);
        }

        public String getCustomerId() {
            return customerId;
        }

        public void setCustomerId(String customerId) {
            this.customerId = customerId;
        }

        public List<CartItem> getItems() {
            return items;
        }

        public void setItems(List<CartItem> items) {
            this.items = items == null ? new ArrayList<>() : new ArrayList<>(items);
        }
    }

    private final Path filePath;
    private final JsonFileStore fileStore;
    private final Map<String, List<CartItem>> cartsByCustomerId = new LinkedHashMap<>();
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public JsonCartRepository(Path dataDir, JsonFileStore fileStore) {
        this.filePath = dataDir.resolve("carts.json");
        this.fileStore = fileStore;
        loadFromDisk();
    }

    private void loadFromDisk() {
        List<StoredCart> loaded = fileStore.readList(filePath, new TypeReference<>() {});
        lock.writeLock().lock();
        try {
            cartsByCustomerId.clear();
            for (StoredCart cart : loaded) {
                if (cart.getCustomerId() != null) {
                    cartsByCustomerId.put(cart.getCustomerId(), new ArrayList<>(cart.getItems()));
                }
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public List<CartItem> findByCustomerId(String customerId) {
        if (customerId == null || customerId.isBlank()) {
            return List.of();
        }
        lock.readLock().lock();
        try {
            List<CartItem> items = cartsByCustomerId.get(customerId);
            if (items == null) {
                return List.of();
            }
            List<CartItem> copy = new ArrayList<>(items.size());
            for (CartItem item : items) {
                copy.add(new CartItem(item.getProductId(), item.getQuantity()));
            }
            return copy;
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public void saveCart(String customerId, List<CartItem> items) {
        lock.writeLock().lock();
        try {
            if (items == null || items.isEmpty()) {
                cartsByCustomerId.remove(customerId);
            } else {
                cartsByCustomerId.put(customerId, new ArrayList<>(items));
            }
            persistAll();
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public void clearCart(String customerId) {
        saveCart(customerId, List.of());
    }

    private void persistAll() {
        List<StoredCart> records = new ArrayList<>(cartsByCustomerId.size());
        for (Map.Entry<String, List<CartItem>> entry : cartsByCustomerId.entrySet()) {
            records.add(new StoredCart(entry.getKey(), entry.getValue()));
        }
        fileStore.writeList(filePath, records);
    }
}
