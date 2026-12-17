package com.shoppilot.repository;

import com.fasterxml.jackson.core.type.TypeReference;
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

/**
 * Thread-safe feature flag repository backed by data/feature-flags.json.
 */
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
        List<FeatureFlag> loaded = fileStore.readList(filePath, new TypeReference<>() {});
        lock.writeLock().lock();
        try {
            flagsById.clear();
            idByKey.clear();
            for (FeatureFlag flag : loaded) {
                if (flag.getId() != null && flag.getKey() != null) {
                    flagsById.put(flag.getId(), flag);
                    idByKey.put(normalizeKey(flag.getKey()), flag.getId());
                }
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
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        lock.readLock().lock();
        try {
            return Optional.ofNullable(flagsById.get(id.trim()));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Optional<FeatureFlag> findByKey(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        lock.readLock().lock();
        try {
            String id = idByKey.get(normalizeKey(key));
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
            idByKey.put(normalizeKey(flag.getKey()), flag.getId());
            fileStore.writeList(filePath, new ArrayList<>(flagsById.values()));
            return flag;
        } finally {
            lock.writeLock().unlock();
        }
    }

    private static String normalizeKey(String key) {
        return key.trim().toUpperCase(Locale.ROOT);
    }
}
