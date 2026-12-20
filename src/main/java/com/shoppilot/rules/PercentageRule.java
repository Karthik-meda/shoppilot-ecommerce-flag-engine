package com.shoppilot.rules;

import com.shoppilot.model.EvaluationContext;
import com.shoppilot.service.ValidationException;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Deterministic percentage rollout using SHA-256 of customerId + flagKey.
 * Unauthenticated guests safely evaluate to false.
 */
public class PercentageRule implements TargetingRule {

    private final int percentage;

    public PercentageRule(String rawValue) {
        try {
            this.percentage = Integer.parseInt(rawValue.trim());
        } catch (Exception e) {
            throw new ValidationException("Percentage rollout must be an integer between 0 and 100.");
        }
        if (this.percentage < 0 || this.percentage > 100) {
            throw new ValidationException("Percentage rollout must be between 0 and 100.");
        }
    }

    @Override
    public boolean evaluate(EvaluationContext context, String flagKey) {
        if (percentage == 0) return false;
        if (context == null || context.customerId() == null || context.customerId().isBlank()) return false;
        if (percentage == 100) return true;
        return computeBucket(context.customerId().trim(), flagKey) < percentage;
    }

    public static int computeBucket(String customerId, String flagKey) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((customerId + ":" + flagKey).getBytes(StandardCharsets.UTF_8));
            int rawInt = ByteBuffer.wrap(hash, 0, 4).getInt();
            return Math.floorMod(rawInt, 100);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    @Override
    public String describe() {
        return "rollout " + percentage + "%";
    }
}
