package com.shoppilot.repository;

import com.shoppilot.model.AuditLog;
import com.shoppilot.util.JsonFileStore;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantReadWriteLock;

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
        List<Map<String, Object>> raw = fileStore.readList(filePath);
        lock.writeLock().lock();
        try {
            entries.clear();
            for (Map<String, Object> item : raw) {
                entries.add(AuditLog.fromMap(item));
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public AuditLog save(AuditLog entry) {
        lock.writeLock().lock();
        try {
            entries.add(entry);
            fileStore.writeList(filePath, entries.stream().map(AuditLog::toMap).toList());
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
