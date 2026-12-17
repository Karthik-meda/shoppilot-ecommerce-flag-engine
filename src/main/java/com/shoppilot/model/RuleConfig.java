package com.shoppilot.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.shoppilot.enums.LogicalOperator;
import com.shoppilot.enums.RuleOperator;
import com.shoppilot.enums.RuleType;

import java.util.ArrayList;
import java.util.List;

/**
 * JSON-serializable rule configuration attached to a FeatureFlag.
 */
public class RuleConfig {

    /** A single leaf condition evaluated by a TargetingRule implementation. */
    public static class RuleCondition {
        private RuleType type;
        private RuleOperator operator;
        private String value;

        public RuleCondition() {
        }

        public RuleCondition(RuleType type, RuleOperator operator, String value) {
            this.type = type;
            this.operator = operator;
            this.value = value;
        }

        public RuleType getType() {
            return type;
        }

        public void setType(RuleType type) {
            this.type = type;
        }

        public RuleOperator getOperator() {
            return operator;
        }

        public void setOperator(RuleOperator operator) {
            this.operator = operator;
        }

        public String getValue() {
            return value;
        }

        public void setValue(String value) {
            this.value = value;
        }
    }

    /** Optional nested group of conditions combined using its own LogicalOperator. */
    public static class RuleGroup {
        private LogicalOperator operator = LogicalOperator.AND;
        private List<RuleCondition> conditions = new ArrayList<>();

        public RuleGroup() {
        }

        public RuleGroup(LogicalOperator operator, List<RuleCondition> conditions) {
            this.operator = operator == null ? LogicalOperator.AND : operator;
            this.conditions = conditions == null ? new ArrayList<>() : new ArrayList<>(conditions);
        }

        public LogicalOperator getOperator() {
            return operator;
        }

        public void setOperator(LogicalOperator operator) {
            this.operator = operator == null ? LogicalOperator.AND : operator;
        }

        public List<RuleCondition> getConditions() {
            return conditions;
        }

        public void setConditions(List<RuleCondition> conditions) {
            this.conditions = conditions == null ? new ArrayList<>() : new ArrayList<>(conditions);
        }
    }

    private LogicalOperator operator = LogicalOperator.AND;
    private List<RuleCondition> conditions = new ArrayList<>();
    private List<RuleGroup> groups = new ArrayList<>();

    public RuleConfig() {
    }

    public RuleConfig(LogicalOperator operator, List<RuleCondition> conditions, List<RuleGroup> groups) {
        this.operator = operator == null ? LogicalOperator.AND : operator;
        this.conditions = conditions == null ? new ArrayList<>() : new ArrayList<>(conditions);
        this.groups = groups == null ? new ArrayList<>() : new ArrayList<>(groups);
    }

    public LogicalOperator getOperator() {
        return operator;
    }

    public void setOperator(LogicalOperator operator) {
        this.operator = operator == null ? LogicalOperator.AND : operator;
    }

    public List<RuleCondition> getConditions() {
        return conditions;
    }

    public void setConditions(List<RuleCondition> conditions) {
        this.conditions = conditions == null ? new ArrayList<>() : new ArrayList<>(conditions);
    }

    public List<RuleGroup> getGroups() {
        return groups;
    }

    public void setGroups(List<RuleGroup> groups) {
        this.groups = groups == null ? new ArrayList<>() : new ArrayList<>(groups);
    }

    @JsonIgnore
    public boolean isEmpty() {
        boolean hasDirectConditions = conditions != null && !conditions.isEmpty();
        boolean hasGroupConditions = groups != null && groups.stream()
                .anyMatch(g -> g.getConditions() != null && !g.getConditions().isEmpty());
        return !hasDirectConditions && !hasGroupConditions;
    }
}
