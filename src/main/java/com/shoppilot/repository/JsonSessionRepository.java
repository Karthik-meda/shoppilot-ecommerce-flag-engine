package com.shoppilot.repository;

import com.shoppilot.model.Session;
import com.shoppilot.util.JsonFileStore;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class JsonSessionRepository implements SessionRepository {

    private final Path filePath;
    private final JsonFileStore fileStore;
    private final Map<String, Session> sessionsById = new LinkedHashMap<>();
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public JsonSessionRepository(Path dataDir, JsonFileStore fileStore) {
        this.filePath = dataDir.resolve("sessions.json");
        this.fileStore = fileStore;
        loadFromDisk();
    }

    private void loadFromDisk() {
        List<Map<String, Object>> raw = fileStore.readList(filePath);
        lock.writeLock().lock();
        try {
            sessionsById.clear();
            Instant now = Instant.now();
            boolean pruned = false;
            for (Map<String, Object> item : raw) {
                Session s = Session.fromMap(item);
                if (s.getSessionId() != null && !s.isExpiredAt(now)) {
                    sessionsById.put(s.getSessionId(), s);
                } else {
                    pruned = true;
                }
            }
            if (pruned) {
                persist();
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Optional<Session> findById(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return Optional.empty();
        lock.readLock().lock();
        try {
            return Optional.ofNullable(sessionsById.get(sessionId));
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public Session save(Session session) {
        lock.writeLock().lock();
        try {
            sessionsById.put(session.getSessionId(), session);
            persist();
            return session;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public boolean deleteById(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return false;
        lock.writeLock().lock();
        try {
            if (sessionsById.remove(sessionId) == null) return false;
            persist();
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public void deleteExpired(Instant now) {
        lock.writeLock().lock();
        try {
            boolean removed = false;
            Iterator<Map.Entry<String, Session>> it = sessionsById.entrySet().iterator();
            while (it.hasNext()) {
                if (it.next().getValue().isExpiredAt(now)) {
                    it.remove();
                    removed = true;
                }
            }
            if (removed) persist();
        } finally {
            lock.writeLock().unlock();
        }
    }

    private void persist() {
        fileStore.writeList(filePath, sessionsById.values().stream().map(Session::toMap).toList());
    }
}
