package com.shoppilot.model;

import java.time.Instant;

/**
 * Persisted server-side login session bound to an HttpOnly cookie.
 */
public class Session {

    private String sessionId;
    private String userId;
    private String createdAt;
    private String expiresAt;

    /** Default constructor required for Jackson deserialization. */
    public Session() {
    }

    public Session(String sessionId, String userId, String createdAt, String expiresAt) {
        this.sessionId = sessionId;
        this.userId = userId;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(String expiresAt) {
        this.expiresAt = expiresAt;
    }

    public boolean isExpiredAt(Instant now) {
        if (expiresAt == null || expiresAt.isBlank()) {
            return true;
        }
        return !now.isBefore(Instant.parse(expiresAt));
    }
}
