package com.shoppilot.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.shoppilot.model.Session;
import com.shoppilot.util.JsonFileStore;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe in-memory session repository backed by data/sessions.json.
 */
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
        List<Session> loaded = fileStore.readList(filePath, new TypeReference<>() {});
        lock.writeLock().lock();
        try {
            sessionsById.clear();
            Instant now = Instant.now();
            boolean pruned = false;
            for (Session session : loaded) {
                if (session.getSessionId() != null && !session.isExpiredAt(now)) {
                    sessionsById.put(session.getSessionId(), session);
                } else {
                    pruned = true;
                }
            }
            if (pruned) {
                fileStore.writeList(filePath, new ArrayList<>(sessionsById.values()));
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public Optional<Session> findById(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return Optional.empty();
        }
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
            fileStore.writeList(filePath, new ArrayList<>(sessionsById.values()));
            return session;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public boolean deleteById(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return false;
        }
        lock.writeLock().lock();
        try {
            Session removed = sessionsById.remove(sessionId);
            if (removed == null) {
                return false;
            }
            fileStore.writeList(filePath, new ArrayList<>(sessionsById.values()));
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @Override
    public void deleteExpired(Instant now) {
        lock.writeLock().lock();
        try {
            boolean removedAny = false;
            Iterator<Map.Entry<String, Session>> it = sessionsById.entrySet().iterator();
            while (it.hasNext()) {
                if (it.next().getValue().isExpiredAt(now)) {
                    it.remove();
                    removedAny = true;
                }
            }
            if (removedAny) {
                fileStore.writeList(filePath, new ArrayList<>(sessionsById.values()));
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
}
