package com.shoppilot.rules;

import com.shoppilot.enums.RuleOperator;
import com.shoppilot.model.EvaluationContext;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Evaluates customer membership eligibility (e.g. PRIME or VIP).
 */
public class MembershipRule implements TargetingRule {

    private final RuleOperator operator;
    private final List<String> allowedMemberships;

    public MembershipRule(RuleOperator operator, String rawValue) {
        this.operator = operator == null ? RuleOperator.EQUALS : operator;
        this.allowedMemberships = parseCsv(rawValue);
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

    private static List<String> parseCsv(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.toUpperCase(Locale.ROOT))
                .toList();
    }
}
