package com.shoppilot.model;

import com.shoppilot.service.ValidationException;
import com.shoppilot.util.JsonUtil;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Domain entity representing a configurable feature flag and its JSON targeting rules.
 */
public class FeatureFlag {

    private String id;
    private String key;
    private String name;
    private String description;
    private boolean enabled;
    private RuleConfig ruleConfig;
    private String updatedAt;
    private String updatedBy;

    public FeatureFlag(
            String id,
            String key,
            String name,
            String description,
            boolean enabled,
            RuleConfig ruleConfig,
            String updatedAt,
            String updatedBy
    ) {
        setId(id);
        setKey(key);
        setName(name);
        setDescription(description);
        this.enabled = enabled;
        setRuleConfig(ruleConfig);
        this.updatedAt = Objects.requireNonNullElseGet(updatedAt, () -> Instant.now().toString());
        this.updatedBy = updatedBy == null ? "system" : updatedBy;
    }

    @SuppressWarnings("unchecked")
    public static FeatureFlag fromMap(Map<String, Object> map) {
        Object rawRules = map.get("ruleConfig");
        RuleConfig ruleConfig = rawRules instanceof Map<?, ?> ruleMap
                ? RuleConfig.fromMap((Map<String, Object>) ruleMap)
                : new RuleConfig();
        return new FeatureFlag(
                JsonUtil.asString(map.get("id")),
                JsonUtil.asString(map.get("key")),
                JsonUtil.asString(map.get("name")),
                JsonUtil.asString(map.get("description")),
                JsonUtil.asBoolean(map.get("enabled"), true),
                ruleConfig,
                JsonUtil.asString(map.get("updatedAt")),
                JsonUtil.asString(map.get("updatedBy"))
        );
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("key", key);
        map.put("name", name);
        map.put("description", description);
        map.put("enabled", enabled);
        map.put("ruleConfig", ruleConfig.toMap());
        map.put("updatedAt", updatedAt);
        map.put("updatedBy", updatedBy);
        return map;
    }

    public String getId() { return id; }

    public void setId(String id) {
        if (id == null || id.isBlank()) throw new ValidationException("Flag ID is required.");
        this.id = id.trim();
    }

    public String getKey() { return key; }

    public void setKey(String key) {
        if (key == null || key.isBlank()) throw new ValidationException("Flag key is required.");
        String normalized = key.trim().toUpperCase();
        if (!normalized.matches("^[A-Z0-9_]+$")) {
            throw new ValidationException("Flag key may contain only uppercase letters, digits, and underscores.");
        }
        this.key = normalized;
    }

    public String getName() { return name; }

    public void setName(String name) {
        if (name == null || name.isBlank()) throw new ValidationException("Flag name is required.");
        this.name = name.trim();
    }

    public String getDescription() { return description; }

    public void setDescription(String description) {
        this.description = description == null ? "" : description.trim();
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public RuleConfig getRuleConfig() { return ruleConfig; }
    public void setRuleConfig(RuleConfig ruleConfig) { this.ruleConfig = ruleConfig == null ? new RuleConfig() : ruleConfig; }

    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }

    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
}
