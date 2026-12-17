package com.shoppilot.rules;

import com.shoppilot.enums.LogicalOperator;
import com.shoppilot.model.EvaluationContext;
import com.shoppilot.model.FeatureFlag;
import com.shoppilot.model.RuleConfig;
import com.shoppilot.model.RuleConfig.RuleCondition;
import com.shoppilot.model.RuleConfig.RuleGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * Evaluates a FeatureFlag configuration against a trusted EvaluationContext.
 *
 * Evaluation order:
 * 1. Global kill switch: if flag.isEnabled() is false, always returns false regardless of rules.
 * 2. Empty rule config: if enabled with no conditions or groups, returns true.
 * 3. Direct conditions and nested RuleGroups are evaluated left-to-right; each group combines its
 *    own conditions with the group's LogicalOperator (AND/OR), and all top-level terms are combined
 *    with RuleConfig.getOperator() (AND/OR).
 */
public class FeatureEvaluator {

    /** Breakdown for a single evaluated rule condition. */
    public record ConditionEvaluation(String ruleDescription, boolean matched) {
    }

    /** Outcome of evaluating a feature flag including human-readable explanation. */
    public record EvaluationResult(
            String flagKey,
            boolean enabled,
            boolean globallyEnabled,
            String reason,
            List<ConditionEvaluation> details
    ) {
    }

    public EvaluationResult evaluate(FeatureFlag flag, EvaluationContext context) {
        if (flag == null) {
            return new EvaluationResult(null, false, false, "Feature flag does not exist.", List.of());
        }

        EvaluationContext safeContext = context == null ? EvaluationContext.anonymous() : context;

        if (!flag.isEnabled()) {
            return new EvaluationResult(
                    flag.getKey(),
                    false,
                    false,
                    "Flag is globally disabled (kill switch off).",
                    List.of()
            );
        }

        RuleConfig ruleConfig = flag.getRuleConfig();
        if (ruleConfig == null || ruleConfig.isEmpty()) {
            return new EvaluationResult(
                    flag.getKey(),
                    true,
                    true,
                    "Flag is globally enabled with no targeting restrictions.",
                    List.of()
            );
        }

        List<ConditionEvaluation> details = new ArrayList<>();
        List<Boolean> topLevelOutcomes = new ArrayList<>();

        if (ruleConfig.getConditions() != null) {
            for (RuleCondition condition : ruleConfig.getConditions()) {
                TargetingRule rule = RuleFactory.fromCondition(condition);
                boolean matched = rule.evaluate(safeContext, flag.getKey());
                details.add(new ConditionEvaluation(rule.describe(), matched));
                topLevelOutcomes.add(matched);
            }
        }

        if (ruleConfig.getGroups() != null) {
            for (RuleGroup group : ruleConfig.getGroups()) {
                if (group.getConditions() == null || group.getConditions().isEmpty()) {
                    continue;
                }
                List<Boolean> groupOutcomes = new ArrayList<>();
                for (RuleCondition condition : group.getConditions()) {
                    TargetingRule rule = RuleFactory.fromCondition(condition);
                    boolean matched = rule.evaluate(safeContext, flag.getKey());
                    details.add(new ConditionEvaluation(rule.describe(), matched));
                    groupOutcomes.add(matched);
                }
                topLevelOutcomes.add(combine(groupOutcomes, group.getOperator()));
            }
        }

        LogicalOperator rootOp = ruleConfig.getOperator() == null ? LogicalOperator.AND : ruleConfig.getOperator();
        boolean result = combine(topLevelOutcomes, rootOp);

        String reason = buildReason(result, rootOp, details);
        return new EvaluationResult(flag.getKey(), result, true, reason, details);
    }

    /**
     * Validates that all conditions inside a RuleConfig can be parsed cleanly before saving.
     */
    public void validateRuleConfig(RuleConfig ruleConfig) {
        if (ruleConfig == null) {
            return;
        }
        if (ruleConfig.getConditions() != null) {
            for (RuleCondition condition : ruleConfig.getConditions()) {
                RuleFactory.fromCondition(condition);
            }
        }
        if (ruleConfig.getGroups() != null) {
            for (RuleGroup group : ruleConfig.getGroups()) {
                if (group.getConditions() != null) {
                    for (RuleCondition condition : group.getConditions()) {
                        RuleFactory.fromCondition(condition);
                    }
                }
            }
        }
    }

    private static boolean combine(List<Boolean> outcomes, LogicalOperator operator) {
        if (outcomes.isEmpty()) {
            return true;
        }
        if (operator == LogicalOperator.OR) {
            return outcomes.stream().anyMatch(Boolean::booleanValue);
        }
        return outcomes.stream().allMatch(Boolean::booleanValue);
    }

    private static String buildReason(
            boolean result,
            LogicalOperator rootOp,
            List<ConditionEvaluation> details
    ) {
        List<String> matched = details.stream()
                .filter(ConditionEvaluation::matched)
                .map(ConditionEvaluation::ruleDescription)
                .toList();
        List<String> failed = details.stream()
                .filter(d -> !d.matched())
                .map(ConditionEvaluation::ruleDescription)
                .toList();

        if (result) {
            return "Enabled (" + rootOp + " matched: " + String.join("; ", matched) + ").";
        }
        return "Disabled (" + rootOp + " not satisfied; unmet: " + String.join("; ", failed) + ").";
    }
}
