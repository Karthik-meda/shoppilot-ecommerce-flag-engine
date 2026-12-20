package com.shoppilot.model;

import com.shoppilot.enums.LogicalOperator;
import com.shoppilot.enums.RuleOperator;
import com.shoppilot.enums.RuleType;
import com.shoppilot.service.ValidationException;
import com.shoppilot.util.JsonUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON-serializable rule configuration attached to a FeatureFlag.
 */
public class RuleConfig {

    public static class RuleCondition {
        private final RuleType type;
        private final RuleOperator operator;
        private final String value;

        public RuleCondition(RuleType type, RuleOperator operator, String value) {
            this.type = type;
            this.operator = operator;
            this.value = value;
        }

        public static RuleCondition fromMap(Map<String, Object> map) {
            String rawType = JsonUtil.asString(map.get("type"));
            String rawOp = JsonUtil.asString(map.get("operator"));
            RuleType type;
            try {
                type = rawType == null ? null : RuleType.valueOf(rawType.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new ValidationException("Unsupported rule type: " + rawType);
            }
            RuleOperator op = null;
            if (rawOp != null && !rawOp.isBlank()) {
                try {
                    op = RuleOperator.valueOf(rawOp.trim().toUpperCase());
                } catch (IllegalArgumentException e) {
                    throw new ValidationException("Unsupported rule operator: " + rawOp);
                }
            }
            return new RuleCondition(type, op, JsonUtil.asString(map.get("value")));
        }

        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("type", type == null ? null : type.name());
            map.put("operator", operator == null ? null : operator.name());
            map.put("value", value);
            return map;
        }

        public RuleType getType() { return type; }
        public RuleOperator getOperator() { return operator; }
        public String getValue() { return value; }
    }

    public static class RuleGroup {
        private final LogicalOperator operator;
        private final List<RuleCondition> conditions;

        public RuleGroup(LogicalOperator operator, List<RuleCondition> conditions) {
            this.operator = operator == null ? LogicalOperator.AND : operator;
            this.conditions = conditions == null ? List.of() : new ArrayList<>(conditions);
        }

        @SuppressWarnings("unchecked")
        public static RuleGroup fromMap(Map<String, Object> map) {
            LogicalOperator op = parseLogical(JsonUtil.asString(map.get("operator")));
            List<RuleCondition> conds = new ArrayList<>();
            if (map.get("conditions") instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> condMap) {
                        conds.add(RuleCondition.fromMap((Map<String, Object>) condMap));
                    }
                }
            }
            return new RuleGroup(op, conds);
        }

        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("operator", operator.name());
            map.put("conditions", conditions.stream().map(RuleCondition::toMap).toList());
            return map;
        }

        public LogicalOperator getOperator() { return operator; }
        public List<RuleCondition> getConditions() { return conditions; }
    }

    private final LogicalOperator operator;
    private final List<RuleCondition> conditions;
    private final List<RuleGroup> groups;

    public RuleConfig() {
        this(LogicalOperator.AND, List.of(), List.of());
    }

    public RuleConfig(LogicalOperator operator, List<RuleCondition> conditions, List<RuleGroup> groups) {
        this.operator = operator == null ? LogicalOperator.AND : operator;
        this.conditions = conditions == null ? List.of() : new ArrayList<>(conditions);
        this.groups = groups == null ? List.of() : new ArrayList<>(groups);
    }

    @SuppressWarnings("unchecked")
    public static RuleConfig fromMap(Map<String, Object> map) {
        if (map == null) {
            return new RuleConfig();
        }
        LogicalOperator op = parseLogical(JsonUtil.asString(map.get("operator")));
        List<RuleCondition> conds = new ArrayList<>();
        if (map.get("conditions") instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> condMap) {
                    conds.add(RuleCondition.fromMap((Map<String, Object>) condMap));
                }
            }
        }
        List<RuleGroup> grps = new ArrayList<>();
        if (map.get("groups") instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> grpMap) {
                    grps.add(RuleGroup.fromMap((Map<String, Object>) grpMap));
                }
            }
        }
        return new RuleConfig(op, conds, grps);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("operator", operator.name());
        map.put("conditions", conditions.stream().map(RuleCondition::toMap).toList());
        map.put("groups", groups.stream().map(RuleGroup::toMap).toList());
        return map;
    }

    public LogicalOperator getOperator() { return operator; }
    public List<RuleCondition> getConditions() { return conditions; }
    public List<RuleGroup> getGroups() { return groups; }

    public boolean isEmpty() {
        boolean hasDirect = !conditions.isEmpty();
        boolean hasGroup = groups.stream().anyMatch(g -> !g.getConditions().isEmpty());
        return !hasDirect && !hasGroup;
    }

    private static LogicalOperator parseLogical(String raw) {
        if (raw == null || raw.isBlank()) {
            return LogicalOperator.AND;
        }
        return LogicalOperator.valueOf(raw.trim().toUpperCase());
    }
}
