package com.shoppilot.rules;

import com.shoppilot.enums.RuleOperator;
import com.shoppilot.model.EvaluationContext;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class MembershipRule implements TargetingRule {

    private final RuleOperator operator;
    private final List<String> allowedMemberships;

    public MembershipRule(RuleOperator operator, String rawValue) {
        this.operator = operator == null ? RuleOperator.EQUALS : operator;
        this.allowedMemberships = rawValue == null ? List.of() : Arrays.stream(rawValue.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.toUpperCase(Locale.ROOT))
                .toList();
    }

    @Override
    public boolean evaluate(EvaluationContext context, String flagKey) {
        if (context == null || context.membershipType() == null || context.membershipType().isBlank()) {
            return false;
        }
        String actual = context.membershipType().trim().toUpperCase(Locale.ROOT);
        if (operator == RuleOperator.EQUALS && !allowedMemberships.isEmpty()) {
            return allowedMemberships.get(0).equals(actual);
        }
        return allowedMemberships.contains(actual);
    }

    @Override
    public String describe() {
        return "membership " + operator + " " + String.join(", ", allowedMemberships);
    }
}
