package com.shoppilot.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.shoppilot.model.AuditLog;
import com.shoppilot.util.JsonFileStore;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe audit log repository backed by data/audit-logs.json.
 */
public class JsonAuditLogRepository implements AuditLogRepository {

    private final Path filePath;
    private final JsonFileStore fileStore;
    private final List<AuditLog> entries = new ArrayList<>();
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public JsonAuditLogRepository(Path dataDir, JsonFileStore fileStore) {
        this.filePath = dataDir.resolve("audit-logs.json");
        this.fileStore = fileStore;
        loadFromDisk();
    }

    private void loadFromDisk() {
        List<AuditLog> loaded = fileStore.readList(filePath, new TypeReference<>() {});
        lock.writeLock().lock();
        try {
            entries.clear();
            entries.addAll(loaded);
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public AuditLog save(AuditLog entry) {
        lock.writeLock().lock();
        try {
            entries.add(entry);
            fileStore.writeList(filePath, entries);
            return entry;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public List<AuditLog> findAll() {
        lock.readLock().lock();
        try {
            List<AuditLog> copy = new ArrayList<>(entries);
            Collections.reverse(copy);
            return copy;
        } finally {
            lock.readLock().unlock();
        }
    }
}
