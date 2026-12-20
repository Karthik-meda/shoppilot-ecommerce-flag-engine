package com.shoppilot.rules;

import com.shoppilot.model.EvaluationContext;

public interface TargetingRule {
    boolean evaluate(EvaluationContext context, String flagKey);
    String describe();
}
