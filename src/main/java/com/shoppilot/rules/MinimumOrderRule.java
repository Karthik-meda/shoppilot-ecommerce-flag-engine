package com.shoppilot.rules;

import com.shoppilot.enums.RuleOperator;
import com.shoppilot.model.EvaluationContext;
import com.shoppilot.service.ValidationException;

import java.math.BigDecimal;

/**
 * Evaluates whether the current order amount meets a minimum threshold.
 */
public class MinimumOrderRule implements TargetingRule {

    private final RuleOperator operator;
    private final BigDecimal threshold;

    public MinimumOrderRule(RuleOperator operator, String rawValue) {
        this.operator = operator == null ? RuleOperator.GTE : operator;
        try {
            this.threshold = new BigDecimal(rawValue.trim());
        } catch (Exception e) {
            throw new ValidationException("Minimum order threshold must be a valid number.");
        }
        if (this.threshold.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("Minimum order threshold cannot be negative.");
        }
    }

    @Override
    public boolean evaluate(EvaluationContext context, String flagKey) {
        if (context == null || context.orderAmount() == null) {
            return false;
        }
        int cmp = context.orderAmount().compareTo(threshold);
        return operator == RuleOperator.GT ? cmp > 0 : cmp >= 0;
    }

    @Override
    public String describe() {
        String symbol = operator == RuleOperator.GT ? ">" : ">=";
        return "orderAmount " + symbol + " " + threshold;
    }
}
