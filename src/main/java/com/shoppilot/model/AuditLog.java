package com.shoppilot.model;

import com.shoppilot.util.JsonUtil;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persisted audit record tracking administrative feature-flag updates.
 */
public class AuditLog {

    private final String id;
    private final String actorUserId;
    private final String action;
    private final String targetKey;
    private final String summary;
    private final String timestamp;

    public AuditLog(
            String id,
            String actorUserId,
            String action,
            String targetKey,
            String summary,
            String timestamp
    ) {
        this.id = id;
        this.actorUserId = actorUserId;
        this.action = action;
        this.targetKey = targetKey;
        this.summary = summary;
        this.timestamp = timestamp;
    }

    public static AuditLog fromMap(Map<String, Object> map) {
        return new AuditLog(
                JsonUtil.asString(map.get("id")),
                JsonUtil.asString(map.get("actorUserId")),
                JsonUtil.asString(map.get("action")),
                JsonUtil.asString(map.get("targetKey")),
                JsonUtil.asString(map.get("summary")),
                JsonUtil.asString(map.get("timestamp"))
        );
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("actorUserId", actorUserId);
        map.put("action", action);
        map.put("targetKey", targetKey);
        map.put("summary", summary);
        map.put("timestamp", timestamp);
        return map;
    }

    public String getId() { return id; }
    public String getActorUserId() { return actorUserId; }
    public String getAction() { return action; }
    public String getTargetKey() { return targetKey; }
    public String getSummary() { return summary; }
    public String getTimestamp() { return timestamp; }
}
