package com.shoppilot.rules;

import com.shoppilot.enums.RuleOperator;
import com.shoppilot.model.EvaluationContext;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class LocationRule implements TargetingRule {

    private final RuleOperator operator;
    private final List<String> targetCities;

    public LocationRule(RuleOperator operator, String rawValue) {
        this.operator = operator == null ? RuleOperator.IN : operator;
        this.targetCities = rawValue == null ? List.of() : Arrays.stream(rawValue.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.toLowerCase(Locale.ROOT))
                .toList();
    }

    @Override
    public boolean evaluate(EvaluationContext context, String flagKey) {
        if (context == null || context.city() == null || context.city().isBlank()) {
            return false;
        }
        String actual = context.city().trim().toLowerCase(Locale.ROOT);
        if (operator == RuleOperator.EQUALS && !targetCities.isEmpty()) {
            return targetCities.get(0).equals(actual);
        }
        return targetCities.contains(actual);
    }

    @Override
    public String describe() {
        return "city " + operator + " [" + String.join(", ", targetCities) + "]";
    }
}
