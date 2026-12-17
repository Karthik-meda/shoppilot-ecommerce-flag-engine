package com.shoppilot.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.shoppilot.model.User;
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
 * Thread-safe in-memory user repository backed by data/users.json.
 */
public class JsonUserRepository implements UserRepository {

    private final Path filePath;
    private final JsonFileStore fileStore;
    private final Map<String, User> usersById = new LinkedHashMap<>();
    private final Map<String, String> idByLoginKey = new LinkedHashMap<>();
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public JsonUserRepository(Path dataDir, JsonFileStore fileStore) {
        this.filePath = dataDir.resolve("users.json");
        this.fileStore = fileStore;
        loadFromDisk();
    }

    private void loadFromDisk() {
        List<User> loaded = fileStore.readList(filePath, new TypeReference<>() {});
        lock.writeLock().lock();
        try {
            usersById.clear();
            idByLoginKey.clear();
            for (User user : loaded) {
                if (user.getId() != null && user.getEmailOrUserId() != null) {
                    usersById.put(user.getId(), user);
                    idByLoginKey.put(normalizeLoginKey(user.getEmailOrUserId()), user.getId());
                }
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public List<User> findAll() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(usersById.values());
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Optional<User> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        lock.readLock().lock();
        try {
            return Optional.ofNullable(usersById.get(id.trim()));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Optional<User> findByEmailOrUserId(String emailOrUserId) {
        if (emailOrUserId == null || emailOrUserId.isBlank()) {
            return Optional.empty();
        }
        lock.readLock().lock();
        try {
            String userId = idByLoginKey.get(normalizeLoginKey(emailOrUserId));
            return userId == null ? Optional.empty() : Optional.ofNullable(usersById.get(userId));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public User save(User user) {
        lock.writeLock().lock();
        try {
            usersById.put(user.getId(), user);
            idByLoginKey.put(normalizeLoginKey(user.getEmailOrUserId()), user.getId());
            fileStore.writeList(filePath, new ArrayList<>(usersById.values()));
            return user;
        } finally {
            lock.writeLock().unlock();
        }
    }

    private static String normalizeLoginKey(String emailOrUserId) {
        return emailOrUserId.trim().toLowerCase(Locale.ROOT);
    }
}
