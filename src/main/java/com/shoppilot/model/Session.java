package com.shoppilot.model;

import com.shoppilot.util.JsonUtil;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persisted server-side login session bound to an HttpOnly cookie.
 */
public class Session {

    private final String sessionId;
    private final String userId;
    private final String createdAt;
    private final String expiresAt;

    public Session(String sessionId, String userId, String createdAt, String expiresAt) {
        this.sessionId = sessionId;
        this.userId = userId;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public static Session fromMap(Map<String, Object> map) {
        return new Session(
                JsonUtil.asString(map.get("sessionId")),
                JsonUtil.asString(map.get("userId")),
                JsonUtil.asString(map.get("createdAt")),
                JsonUtil.asString(map.get("expiresAt"))
        );
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("sessionId", sessionId);
        map.put("userId", userId);
        map.put("createdAt", createdAt);
        map.put("expiresAt", expiresAt);
        return map;
    }

    public String getSessionId() { return sessionId; }
    public String getUserId() { return userId; }
    public String getCreatedAt() { return createdAt; }
    public String getExpiresAt() { return expiresAt; }

    public boolean isExpiredAt(Instant now) {
        if (expiresAt == null || expiresAt.isBlank()) return true;
        return !now.isBefore(Instant.parse(expiresAt));
    }
}
