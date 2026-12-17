package com.shoppilot.model;

/**
 * Persisted audit record tracking important administrative changes such as feature flag updates.
 */
public class AuditLog {

    private String id;
    private String actorUserId;
    private String action;
    private String targetKey;
    private String summary;
    private String timestamp;

    /** Default constructor required for Jackson deserialization. */
    public AuditLog() {
    }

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

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getActorUserId() {
        return actorUserId;
    }

    public void setActorUserId(String actorUserId) {
        this.actorUserId = actorUserId;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getTargetKey() {
        return targetKey;
    }

    public void setTargetKey(String targetKey) {
        this.targetKey = targetKey;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }
}
