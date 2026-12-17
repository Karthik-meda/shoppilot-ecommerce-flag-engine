package com.shoppilot.service;

import com.shoppilot.enums.LogicalOperator;
import com.shoppilot.enums.RuleOperator;
import com.shoppilot.enums.RuleType;
import com.shoppilot.enums.UserRole;
import com.shoppilot.model.EvaluationContext;
import com.shoppilot.model.FeatureFlag;
import com.shoppilot.model.RuleConfig;
import com.shoppilot.model.RuleConfig.RuleCondition;
import com.shoppilot.repository.FeatureFlagRepository;
import com.shoppilot.rules.FeatureEvaluator;
import com.shoppilot.rules.FeatureEvaluator.EvaluationResult;
import com.shoppilot.service.AuthService.UserProfile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Coordinates feature flag seeding, lookup, and trusted runtime evaluation.
 */
public class FeatureFlagService {

    private final FeatureFlagRepository flagRepository;
    private final FeatureEvaluator evaluator;

    public FeatureFlagService(FeatureFlagRepository flagRepository, FeatureEvaluator evaluator) {
        this.flagRepository = flagRepository;
        this.evaluator = evaluator;
    }

    /**
     * Seeds the four specification demo flags when no flags exist yet.
     */
    public void ensureDefaultFlags() {
        if (!flagRepository.findAll().isEmpty()) {
            return;
        }

        String now = Instant.now().toString();

        flagRepository.save(new FeatureFlag(
                "flag-free-delivery",
                "FREE_DELIVERY",
                "Free Delivery",
                "Enabled for eligible members (PRIME/VIP) OR orders >= ₹999.",
                true,
                new RuleConfig(
                        LogicalOperator.OR,
                        List.of(
                                new RuleCondition(RuleType.MEMBERSHIP, RuleOperator.IN, "PRIME,VIP"),
                                new RuleCondition(RuleType.MIN_ORDER_AMOUNT, RuleOperator.GTE, "999")
                        ),
                        List.of()
                ),
                now,
                "system"
        ));

        flagRepository.save(new FeatureFlag(
                "flag-new-checkout-ui",
                "NEW_CHECKOUT_UI",
                "New Checkout UI",
                "Gradual rollout enabled for a stable 30% cohort of authenticated customers.",
                true,
                new RuleConfig(
                        LogicalOperator.AND,
                        List.of(new RuleCondition(RuleType.PERCENTAGE, RuleOperator.ROLLOUT, "30")),
                        List.of()
                ),
                now,
                "system"
        ));

        flagRepository.save(new FeatureFlag(
                "flag-express-delivery",
                "EXPRESS_DELIVERY",
                "Express Delivery",
                "Location targeting enabled for customers in Hyderabad or Bengaluru.",
                true,
                new RuleConfig(
                        LogicalOperator.AND,
                        List.of(new RuleCondition(RuleType.LOCATION, RuleOperator.IN, "Hyderabad,Bengaluru")),
                        List.of()
                ),
                now,
                "system"
        ));

        flagRepository.save(new FeatureFlag(
                "flag-new-payment-option",
                "NEW_PAYMENT_OPTION",
                "New Demo Payment Option",
                "Global kill switch controlling visibility of the Pay on Demo UPI option.",
                true,
                new RuleConfig(LogicalOperator.AND, List.of(), List.of()),
                now,
                "system"
        ));
    }

    /**
     * Evaluates a flag key using only server-trusted user attributes and backend order subtotal.
     */
    public EvaluationResult evaluateForUser(String key, UserProfile user, BigDecimal orderAmount) {
        FeatureFlag flag = flagRepository.findByKey(key)
                .orElseThrow(() -> new ResourceNotFoundException("Feature flag not found: " + key));

        EvaluationContext context = buildTrustedContext(user, orderAmount);
        return evaluator.evaluate(flag, context);
    }

    /**
     * Safe helper for internal services: returns false if the flag is missing or disabled.
     */
    public boolean isEnabledForUser(String key, UserProfile user, BigDecimal orderAmount) {
        return flagRepository.findByKey(key)
                .map(flag -> evaluator.evaluate(flag, buildTrustedContext(user, orderAmount)).enabled())
                .orElse(false);
    }

    private static EvaluationContext buildTrustedContext(UserProfile user, BigDecimal orderAmount) {
        BigDecimal safeAmount = orderAmount == null ? BigDecimal.ZERO : orderAmount;
        if (user == null || user.role() != UserRole.CUSTOMER) {
            return new EvaluationContext(null, null, safeAmount, null);
        }
        return new EvaluationContext(user.id(), user.membershipType(), safeAmount, user.city());
    }
}
