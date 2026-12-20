package com.shoppilot.repository;

import com.shoppilot.model.CartItem;
import com.shoppilot.util.JsonFileStore;
import com.shoppilot.util.JsonUtil;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class JsonCartRepository implements CartRepository {

    private final Path filePath;
    private final JsonFileStore fileStore;
    private final Map<String, List<CartItem>> cartsByCustomerId = new LinkedHashMap<>();
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public JsonCartRepository(Path dataDir, JsonFileStore fileStore) {
        this.filePath = dataDir.resolve("carts.json");
        this.fileStore = fileStore;
        loadFromDisk();
    }

    @SuppressWarnings("unchecked")
    private void loadFromDisk() {
        List<Map<String, Object>> raw = fileStore.readList(filePath);
        lock.writeLock().lock();
        try {
            cartsByCustomerId.clear();
            for (Map<String, Object> entry : raw) {
                String customerId = JsonUtil.asString(entry.get("customerId"));
                if (customerId == null) continue;
                List<CartItem> items = new ArrayList<>();
                if (entry.get("items") instanceof List<?> rawItems) {
                    for (Object itemObj : rawItems) {
                        if (itemObj instanceof Map<?, ?> itemMap) {
                            items.add(CartItem.fromMap((Map<String, Object>) itemMap));
                        }
                    }
                }
                cartsByCustomerId.put(customerId, items);
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public List<CartItem> findByCustomerId(String customerId) {
        if (customerId == null || customerId.isBlank()) return List.of();
        lock.readLock().lock();
        try {
            List<CartItem> items = cartsByCustomerId.get(customerId);
            if (items == null) return List.of();
            return items.stream().map(i -> new CartItem(i.getProductId(), i.getQuantity())).toList();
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
            List<Map<String, Object>> serialized = new ArrayList<>();
            for (Map.Entry<String, List<CartItem>> e : cartsByCustomerId.entrySet()) {
                Map<String, Object> record = new LinkedHashMap<>();
                record.put("customerId", e.getKey());
                record.put("items", e.getValue().stream().map(CartItem::toMap).toList());
                serialized.add(record);
            }
            fileStore.writeList(filePath, serialized);
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public void clearCart(String customerId) {
        saveCart(customerId, List.of());
    }
}
