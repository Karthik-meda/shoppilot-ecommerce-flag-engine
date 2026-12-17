package com.shoppilot.model;

import java.math.BigDecimal;

/**
 * Trusted server-side context passed into feature flag evaluation.
 */
public record EvaluationContext(
        String customerId,
        String membershipType,
        BigDecimal orderAmount,
        String city
) {
    public static EvaluationContext anonymous() {
        return new EvaluationContext(null, null, BigDecimal.ZERO, null);
    }
}
