import crypto from "node:crypto";
import { LogicalOperator, RuleOperator, RuleType, UserRole } from "../enums/constants.js";
import { FeatureFlag } from "../models/FeatureFlag.js";
import { createRule } from "../rules/targetingRules.js";
import { ConflictError, NotFoundError, ValidationError } from "../utils/errors.js";

export class FeatureFlagService {
    constructor(flagRepository, evaluator, auditLogRepository = null) {
        this.flagRepository = flagRepository;
        this.evaluator = evaluator;
        this.auditLogRepository = auditLogRepository;
    }

    ensureDefaultFlags() {
        if (this.flagRepository.findAll().length > 0) return;

        const now = new Date().toISOString();
        const defaults = [
            new FeatureFlag({
                id: "flag-free-delivery",
                key: "FREE_DELIVERY",
                name: "Free Delivery",
                description: "Enabled for eligible members (PRIME/VIP) OR orders >= ₹999.",
                enabled: true,
                ruleConfig: {
                    operator: LogicalOperator.OR,
                    conditions: [
                        { type: RuleType.MEMBERSHIP, operator: RuleOperator.IN, value: "PRIME,VIP" },
                        { type: RuleType.MIN_ORDER_AMOUNT, operator: RuleOperator.GTE, value: "999" }
                    ],
                    groups: []
                },
                updatedAt: now,
                updatedBy: "system"
            }),
            new FeatureFlag({
                id: "flag-new-checkout-ui",
                key: "NEW_CHECKOUT_UI",
                name: "New Checkout UI",
                description: "Gradual rollout enabled for a stable 30% cohort of authenticated customers.",
                enabled: true,
                ruleConfig: {
                    operator: LogicalOperator.AND,
                    conditions: [{ type: RuleType.PERCENTAGE, operator: RuleOperator.ROLLOUT, value: "30" }],
                    groups: []
                },
                updatedAt: now,
                updatedBy: "system"
            }),
            new FeatureFlag({
                id: "flag-express-delivery",
                key: "EXPRESS_DELIVERY",
                name: "Express Delivery",
                description: "Location targeting enabled for customers in Hyderabad or Bengaluru.",
                enabled: true,
                ruleConfig: {
                    operator: LogicalOperator.AND,
                    conditions: [{ type: RuleType.LOCATION, operator: RuleOperator.IN, value: "Hyderabad,Bengaluru" }],
                    groups: []
                },
                updatedAt: now,
                updatedBy: "system"
            }),
            new FeatureFlag({
                id: "flag-new-payment-option",
                key: "NEW_PAYMENT_OPTION",
                name: "New Demo Payment Option",
                description: "Global kill switch controlling visibility of the Pay on Demo UPI option.",
                enabled: true,
                ruleConfig: { operator: LogicalOperator.AND, conditions: [], groups: [] },
                updatedAt: now,
                updatedBy: "system"
            })
        ];

        for (const flag of defaults) {
            this.flagRepository.save(flag);
        }
    }

    listAllFlags() {
        return this.flagRepository.findAll().map((flag) => ({
            ...flag.toJSON(),
            ruleSummary: summarizeRules(flag.ruleConfig)
        }));
    }

    createFlag(payload, actor) {
        if (!payload) throw new ValidationError("Feature flag payload is required.");
        if (!payload.key || !String(payload.key).trim()) {
            throw new ValidationError("Flag key is required.");
        }

        const normalizedKey = String(payload.key).trim().toUpperCase();
        if (this.flagRepository.findByKey(normalizedKey)) {
            throw new ConflictError(`A feature flag with key '${normalizedKey}' already exists.`);
        }

        const ruleConfig = payload.ruleConfig || { operator: LogicalOperator.AND, conditions: [], groups: [] };
        this.evaluator.validateRuleConfig(ruleConfig);

        const actorId = actor?.emailOrUserId || "system";
        const flag = new FeatureFlag({
            id: `flag-${crypto.randomUUID().slice(0, 8)}`,
            key: normalizedKey,
            name: payload.name,
            description: payload.description || "",
            enabled: payload.enabled === undefined || payload.enabled === null ? true : Boolean(payload.enabled),
            ruleConfig,
            updatedAt: new Date().toISOString(),
            updatedBy: actorId
        });

        this.flagRepository.save(flag);
        this.recordAudit(
            actorId,
            "CREATE_FLAG",
            flag.key,
            `Created flag (enabled=${flag.enabled}, rules=${summarizeRules(flag.ruleConfig)})`
        );

        return { ...flag.toJSON(), ruleSummary: summarizeRules(flag.ruleConfig) };
    }

    updateFlag(id, payload, actor) {
        if (!payload) throw new ValidationError("Feature flag payload is required.");

        const existing = this.flagRepository.findById(id);
        if (!existing) throw new NotFoundError(`Feature flag not found: ${id}`);

        const prevEnabled = existing.enabled;
        const prevSummary = summarizeRules(existing.ruleConfig);

        if (payload.name !== undefined && payload.name !== null) existing.name = payload.name;
        if (payload.description !== undefined && payload.description !== null) existing.description = payload.description;
        if (payload.enabled !== undefined && payload.enabled !== null) existing.enabled = payload.enabled;
        if (payload.ruleConfig !== undefined && payload.ruleConfig !== null) {
            this.evaluator.validateRuleConfig(payload.ruleConfig);
            existing.ruleConfig = payload.ruleConfig;
        }

        const actorId = actor?.emailOrUserId || "system";
        existing.touch(actorId);
        this.flagRepository.save(existing);

        const newSummary = summarizeRules(existing.ruleConfig);
        const action = prevEnabled !== existing.enabled && prevSummary === newSummary ? "TOGGLE_FLAG" : "UPDATE_FLAG";
        this.recordAudit(
            actorId,
            action,
            existing.key,
            `enabled=${prevEnabled}->${existing.enabled}; rules=${newSummary}`
        );

        return { ...existing.toJSON(), ruleSummary: newSummary };
    }

    previewFlag(key, previewContext = {}) {
        const flag = this.flagRepository.findByKey(key);
        if (!flag) throw new NotFoundError(`Feature flag not found: ${key}`);

        return this.evaluator.evaluate(flag, {
            customerId: previewContext?.customerId || null,
            membershipType: previewContext?.membershipType || null,
            orderAmount: previewContext?.orderAmount ?? 0,
            city: previewContext?.city || null
        });
    }

    evaluateForUser(key, user, orderAmount = 0) {
        const flag = this.flagRepository.findByKey(key);
        if (!flag) throw new NotFoundError(`Feature flag not found: ${key}`);
        return this.evaluator.evaluate(flag, buildTrustedContext(user, orderAmount));
    }

    isEnabledForUser(key, user, orderAmount = 0) {
        const flag = this.flagRepository.findByKey(key);
        if (!flag) return false;
        return this.evaluator.evaluate(flag, buildTrustedContext(user, orderAmount)).enabled;
    }

    recordAudit(actorUserId, action, targetKey, summary) {
        if (!this.auditLogRepository) return;
        this.auditLogRepository.save({
            id: `aud-${crypto.randomUUID().slice(0, 8)}`,
            actorUserId,
            action,
            targetKey,
            summary,
            timestamp: new Date().toISOString()
        });
    }
}

function buildTrustedContext(user, orderAmount = 0) {
    const safeAmount = Number(orderAmount) || 0;
    if (!user || user.role !== UserRole.CUSTOMER) {
        return { customerId: null, membershipType: null, orderAmount: safeAmount, city: null };
    }
    return {
        customerId: user.id,
        membershipType: user.membershipType || null,
        orderAmount: safeAmount,
        city: user.city || null
    };
}

function summarizeRules(ruleConfig) {
    const direct = ruleConfig?.conditions || [];
    const groups = (ruleConfig?.groups || []).filter((g) => g.conditions?.length);
    if (direct.length === 0 && groups.length === 0) {
        return "Global kill switch (all users when enabled)";
    }

    const parts = direct.map((c) => createRule(c).describe());
    for (const g of groups) {
        const groupParts = g.conditions.map((c) => createRule(c).describe());
        parts.push(`(${groupParts.join(` ${g.operator || LogicalOperator.AND} `)})`);
    }
    const op = ruleConfig?.operator || LogicalOperator.AND;
    return parts.join(` ${op} `);
}
