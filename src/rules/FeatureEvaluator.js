import { LogicalOperator } from "../enums/constants.js";
import { createRule } from "./targetingRules.js";

/**
 * Evaluates a FeatureFlag configuration against a trusted customer context.
 *
 * Evaluation order:
 * 1. Global kill switch: if flag.enabled is false, always returns false.
 * 2. Empty rule config: if enabled with no conditions/groups, returns true.
 * 3. Direct conditions and nested groups are evaluated left-to-right; each group combines
 *    its conditions using group.operator (AND/OR), and top-level terms combine via ruleConfig.operator.
 */
export class FeatureEvaluator {
    evaluate(flag, context = {}) {
        if (!flag) {
            return { flagKey: null, enabled: false, globallyEnabled: false, reason: "Feature flag does not exist.", details: [] };
        }

        if (!flag.enabled) {
            return {
                flagKey: flag.key,
                enabled: false,
                globallyEnabled: false,
                reason: "Flag is globally disabled (kill switch off).",
                details: []
            };
        }

        const ruleConfig = flag.ruleConfig || { operator: LogicalOperator.AND, conditions: [], groups: [] };
        const directConditions = ruleConfig.conditions || [];
        const groups = (ruleConfig.groups || []).filter((g) => g.conditions && g.conditions.length > 0);

        if (directConditions.length === 0 && groups.length === 0) {
            return {
                flagKey: flag.key,
                enabled: true,
                globallyEnabled: true,
                reason: "Flag is globally enabled with no targeting restrictions.",
                details: []
            };
        }

        const details = [];
        const outcomes = [];

        for (const condition of directConditions) {
            const rule = createRule(condition);
            const matched = rule.evaluate(context, flag.key);
            details.push({ ruleDescription: rule.describe(), matched });
            outcomes.push(matched);
        }

        for (const group of groups) {
            const groupOutcomes = [];
            for (const condition of group.conditions) {
                const rule = createRule(condition);
                const matched = rule.evaluate(context, flag.key);
                details.push({ ruleDescription: rule.describe(), matched });
                groupOutcomes.push(matched);
            }
            outcomes.push(combine(groupOutcomes, group.operator || LogicalOperator.AND));
        }

        const rootOp = ruleConfig.operator === LogicalOperator.OR ? LogicalOperator.OR : LogicalOperator.AND;
        const enabled = combine(outcomes, rootOp);

        const matchedRules = details.filter((d) => d.matched).map((d) => d.ruleDescription);
        const failedRules = details.filter((d) => !d.matched).map((d) => d.ruleDescription);
        const reason = enabled
            ? `Enabled (${rootOp} matched: ${matchedRules.join("; ")}).`
            : `Disabled (${rootOp} not satisfied; unmet: ${failedRules.join("; ")}).`;

        return {
            flagKey: flag.key,
            enabled,
            globallyEnabled: true,
            reason,
            details
        };
    }

    validateRuleConfig(ruleConfig) {
        if (!ruleConfig) return;
        for (const condition of ruleConfig.conditions || []) {
            createRule(condition);
        }
        for (const group of ruleConfig.groups || []) {
            for (const condition of group.conditions || []) {
                createRule(condition);
            }
        }
    }
}

function combine(outcomes, operator) {
    if (outcomes.length === 0) return true;
    return operator === LogicalOperator.OR
        ? outcomes.some(Boolean)
        : outcomes.every(Boolean);
}
