package com.shoppilot.rules;

import com.shoppilot.model.RuleConfig.RuleCondition;
import com.shoppilot.service.ValidationException;

/**
 * Instantiates the appropriate TargetingRule strategy from persisted JSON rule configuration.
 */
public final class RuleFactory {

    private RuleFactory() {
    }

    public static TargetingRule fromCondition(RuleCondition condition) {
        if (condition == null || condition.getType() == null) {
            throw new ValidationException("Rule condition type is required.");
        }
        if (condition.getValue() == null || condition.getValue().isBlank()) {
            throw new ValidationException("Rule condition value is required for " + condition.getType() + ".");
        }

        return switch (condition.getType()) {
            case MEMBERSHIP -> new MembershipRule(condition.getOperator(), condition.getValue());
            case MIN_ORDER_AMOUNT -> new MinimumOrderRule(condition.getOperator(), condition.getValue());
            case LOCATION -> new LocationRule(condition.getOperator(), condition.getValue());
            case PERCENTAGE -> new PercentageRule(condition.getValue());
        };
    }
}
