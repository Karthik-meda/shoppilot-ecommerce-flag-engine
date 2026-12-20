package com.shoppilot.repository;

import com.shoppilot.model.FeatureFlag;
import com.shoppilot.util.JsonFileStore;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class JsonFeatureFlagRepository implements FeatureFlagRepository {

    private final Path filePath;
    private final JsonFileStore fileStore;
    private final Map<String, FeatureFlag> flagsById = new LinkedHashMap<>();
    private final Map<String, String> idByKey = new LinkedHashMap<>();
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public JsonFeatureFlagRepository(Path dataDir, JsonFileStore fileStore) {
        this.filePath = dataDir.resolve("feature-flags.json");
        this.fileStore = fileStore;
        loadFromDisk();
    }

    private void loadFromDisk() {
        List<Map<String, Object>> raw = fileStore.readList(filePath);
        lock.writeLock().lock();
        try {
            flagsById.clear();
            idByKey.clear();
            for (Map<String, Object> item : raw) {
                FeatureFlag flag = FeatureFlag.fromMap(item);
                flagsById.put(flag.getId(), flag);
                idByKey.put(normalize(flag.getKey()), flag.getId());
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public List<FeatureFlag> findAll() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(flagsById.values());
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Optional<FeatureFlag> findById(String id) {
        if (id == null || id.isBlank()) return Optional.empty();
        lock.readLock().lock();
        try {
            return Optional.ofNullable(flagsById.get(id.trim()));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Optional<FeatureFlag> findByKey(String key) {
        if (key == null || key.isBlank()) return Optional.empty();
        lock.readLock().lock();
        try {
            String id = idByKey.get(normalize(key));
            return id == null ? Optional.empty() : Optional.ofNullable(flagsById.get(id));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public FeatureFlag save(FeatureFlag flag) {
        lock.writeLock().lock();
        try {
            flagsById.put(flag.getId(), flag);
            idByKey.put(normalize(flag.getKey()), flag.getId());
            fileStore.writeList(filePath, flagsById.values().stream().map(FeatureFlag::toMap).toList());
            return flag;
        } finally {
            lock.writeLock().unlock();
        }
    }

    private static String normalize(String key) {
        return key.trim().toUpperCase(Locale.ROOT);
    }
}
