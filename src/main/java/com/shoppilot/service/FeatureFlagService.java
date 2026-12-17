package com.shoppilot.service;

import com.shoppilot.enums.LogicalOperator;
import com.shoppilot.enums.RuleOperator;
import com.shoppilot.enums.RuleType;
import com.shoppilot.enums.UserRole;
import com.shoppilot.model.AuditLog;
import com.shoppilot.model.EvaluationContext;
import com.shoppilot.model.FeatureFlag;
import com.shoppilot.model.RuleConfig;
import com.shoppilot.model.RuleConfig.RuleCondition;
import com.shoppilot.model.RuleConfig.RuleGroup;
import com.shoppilot.repository.AuditLogRepository;
import com.shoppilot.repository.FeatureFlagRepository;
import com.shoppilot.rules.FeatureEvaluator;
import com.shoppilot.rules.FeatureEvaluator.EvaluationResult;
import com.shoppilot.rules.RuleFactory;
import com.shoppilot.service.AuthService.UserProfile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Coordinates feature flag seeding, admin CRUD, preview evaluation, audit logging, and runtime lookup.
 */
public class FeatureFlagService {

    /** Request payload for creating or updating a feature flag. */
    public record FlagRequest(
            String key,
            String name,
            String description,
            Boolean enabled,
            RuleConfig ruleConfig
    ) {
    }

    /** Sample customer context submitted in admin preview evaluation. */
    public record PreviewRequest(
            String customerId,
            String membershipType,
            BigDecimal orderAmount,
            String city
    ) {
    }

    /** Read model returned to Admin UI with human-readable rule summary. */
    public record FlagView(
            String id,
            String key,
            String name,
            String description,
            boolean enabled,
            RuleConfig ruleConfig,
            String ruleSummary,
            String updatedAt,
            String updatedBy
    ) {
        public static FlagView from(FeatureFlag flag) {
            return new FlagView(
                    flag.getId(),
                    flag.getKey(),
                    flag.getName(),
                    flag.getDescription(),
                    flag.isEnabled(),
                    flag.getRuleConfig(),
                    summarizeRules(flag.getRuleConfig()),
                    flag.getUpdatedAt(),
                    flag.getUpdatedBy()
            );
        }
    }

    private final FeatureFlagRepository flagRepository;
    private final FeatureEvaluator evaluator;
    private final AuditLogRepository auditLogRepository;

    public FeatureFlagService(FeatureFlagRepository flagRepository, FeatureEvaluator evaluator) {
        this(flagRepository, evaluator, null);
    }

    public FeatureFlagService(
            FeatureFlagRepository flagRepository,
            FeatureEvaluator evaluator,
            AuditLogRepository auditLogRepository
    ) {
        this.flagRepository = flagRepository;
        this.evaluator = evaluator;
        this.auditLogRepository = auditLogRepository;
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

    public List<FlagView> listAllFlags() {
        return flagRepository.findAll().stream()
                .map(FlagView::from)
                .toList();
    }

    public FlagView createFlag(FlagRequest request, UserProfile actor) {
        if (request == null) {
            throw new ValidationException("Feature flag payload is required.");
        }
        if (request.key() == null || request.key().isBlank()) {
            throw new ValidationException("Flag key is required.");
        }

        String normalizedKey = request.key().trim().toUpperCase(Locale.ROOT);
        if (flagRepository.findByKey(normalizedKey).isPresent()) {
            throw new ConflictException("A feature flag with key '" + normalizedKey + "' already exists.");
        }

        RuleConfig ruleConfig = request.ruleConfig() == null ? new RuleConfig() : request.ruleConfig();
        evaluator.validateRuleConfig(ruleConfig);

        String id = "flag-" + UUID.randomUUID().toString().substring(0, 8);
        String now = Instant.now().toString();
        String actorId = actor == null ? "system" : actor.emailOrUserId();
        boolean enabled = request.enabled() == null || request.enabled();

        FeatureFlag created = new FeatureFlag(
                id,
                normalizedKey,
                request.name(),
                request.description(),
                enabled,
                ruleConfig,
                now,
                actorId
        );

        flagRepository.save(created);
        recordAudit(actorId, "CREATE_FLAG", created.getKey(),
                "Created flag (enabled=" + created.isEnabled() + ", rules=" + summarizeRules(ruleConfig) + ")");
        return FlagView.from(created);
    }

    public FlagView updateFlag(String id, FlagRequest request, UserProfile actor) {
        if (request == null) {
            throw new ValidationException("Feature flag payload is required.");
        }

        FeatureFlag existing = flagRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Feature flag not found: " + id));

        boolean previousEnabled = existing.isEnabled();
        String previousSummary = summarizeRules(existing.getRuleConfig());

        if (request.name() != null) {
            existing.setName(request.name());
        }
        if (request.description() != null) {
            existing.setDescription(request.description());
        }
        if (request.enabled() != null) {
            existing.setEnabled(request.enabled());
        }
        if (request.ruleConfig() != null) {
            evaluator.validateRuleConfig(request.ruleConfig());
            existing.setRuleConfig(request.ruleConfig());
        }

        String actorId = actor == null ? "system" : actor.emailOrUserId();
        existing.setUpdatedAt(Instant.now().toString());
        existing.setUpdatedBy(actorId);

        flagRepository.save(existing);

        String newSummary = summarizeRules(existing.getRuleConfig());
        String action = (previousEnabled != existing.isEnabled() && previousSummary.equals(newSummary))
                ? "TOGGLE_FLAG"
                : "UPDATE_FLAG";
        String auditSummary = "enabled=" + previousEnabled + "->" + existing.isEnabled()
                + "; rules=" + newSummary;
        recordAudit(actorId, action, existing.getKey(), auditSummary);

        return FlagView.from(existing);
    }

    public EvaluationResult previewFlag(String key, PreviewRequest previewRequest) {
        FeatureFlag flag = flagRepository.findByKey(key)
                .orElseThrow(() -> new ResourceNotFoundException("Feature flag not found: " + key));

        EvaluationContext context = previewRequest == null
                ? EvaluationContext.anonymous()
                : new EvaluationContext(
                        previewRequest.customerId(),
                        previewRequest.membershipType(),
                        previewRequest.orderAmount() == null ? BigDecimal.ZERO : previewRequest.orderAmount(),
                        previewRequest.city()
                );

        return evaluator.evaluate(flag, context);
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

    private void recordAudit(String actorUserId, String action, String targetKey, String summary) {
        if (auditLogRepository == null) {
            return;
        }
        auditLogRepository.save(new AuditLog(
                "aud-" + UUID.randomUUID().toString().substring(0, 8),
                actorUserId,
                action,
                targetKey,
                summary,
                Instant.now().toString()
        ));
    }

    private static String summarizeRules(RuleConfig ruleConfig) {
        if (ruleConfig == null || ruleConfig.isEmpty()) {
            return "Global kill switch (all users when enabled)";
        }

        List<String> parts = new ArrayList<>();
        if (ruleConfig.getConditions() != null) {
            for (RuleCondition c : ruleConfig.getConditions()) {
                parts.add(RuleFactory.fromCondition(c).describe());
            }
        }
        if (ruleConfig.getGroups() != null) {
            for (RuleGroup g : ruleConfig.getGroups()) {
                if (g.getConditions() != null && !g.getConditions().isEmpty()) {
                    List<String> groupParts = g.getConditions().stream()
                            .map(c -> RuleFactory.fromCondition(c).describe())
                            .toList();
                    parts.add("(" + String.join(" " + g.getOperator() + " ", groupParts) + ")");
                }
            }
        }

        LogicalOperator op = ruleConfig.getOperator() == null ? LogicalOperator.AND : ruleConfig.getOperator();
        return String.join(" " + op + " ", parts);
    }

    private static EvaluationContext buildTrustedContext(UserProfile user, BigDecimal orderAmount) {
        BigDecimal safeAmount = orderAmount == null ? BigDecimal.ZERO : orderAmount;
        if (user == null || user.role() != UserRole.CUSTOMER) {
            return new EvaluationContext(null, null, safeAmount, null);
        }
        return new EvaluationContext(user.id(), user.membershipType(), safeAmount, user.city());
    }
}
