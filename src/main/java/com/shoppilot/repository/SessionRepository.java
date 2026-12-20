package com.shoppilot.repository;

import com.shoppilot.model.Session;

import java.time.Instant;
import java.util.Optional;

public interface SessionRepository {
    Optional<Session> findById(String sessionId);
    Session save(Session session);
    boolean deleteById(String sessionId);
    void deleteExpired(Instant now);
}
