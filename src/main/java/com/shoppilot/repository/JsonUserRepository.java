package com.shoppilot.repository;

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
        List<Map<String, Object>> raw = fileStore.readList(filePath);
        lock.writeLock().lock();
        try {
            usersById.clear();
            idByLoginKey.clear();
            for (Map<String, Object> item : raw) {
                User user = User.fromMap(item);
                usersById.put(user.getId(), user);
                idByLoginKey.put(normalize(user.getEmailOrUserId()), user.getId());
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
        if (id == null || id.isBlank()) return Optional.empty();
        lock.readLock().lock();
        try {
            return Optional.ofNullable(usersById.get(id.trim()));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Optional<User> findByEmailOrUserId(String emailOrUserId) {
        if (emailOrUserId == null || emailOrUserId.isBlank()) return Optional.empty();
        lock.readLock().lock();
        try {
            String userId = idByLoginKey.get(normalize(emailOrUserId));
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
            idByLoginKey.put(normalize(user.getEmailOrUserId()), user.getId());
            fileStore.writeList(filePath, usersById.values().stream().map(User::toMap).toList());
            return user;
        } finally {
            lock.writeLock().unlock();
        }
    }

    private static String normalize(String loginKey) {
        return loginKey.trim().toLowerCase(Locale.ROOT);
    }
}
