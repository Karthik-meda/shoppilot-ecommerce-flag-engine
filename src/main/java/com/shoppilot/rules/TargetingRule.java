package com.shoppilot.rules;

import com.shoppilot.model.EvaluationContext;

/**
 * Strategy interface for evaluating a single feature-flag targeting rule against an EvaluationContext.
 */
public interface TargetingRule {

    boolean evaluate(EvaluationContext context, String flagKey);

    String describe();
}
