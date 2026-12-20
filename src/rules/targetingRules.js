import crypto from "node:crypto";
import { RuleOperator, RuleType } from "../enums/constants.js";
import { ValidationError } from "../utils/errors.js";

/**
 * Base Strategy class for feature-flag targeting rules.
 * Subclasses override evaluate(context, flagKey) and describe().
 */
export class TargetingRule {
    evaluate(_context, _flagKey) {
        throw new Error("Subclasses must implement evaluate(context, flagKey).");
    }

    describe() {
        return "TargetingRule";
    }
}

export class MembershipRule extends TargetingRule {
    constructor(operator, rawValue) {
        super();
        this.operator = operator || RuleOperator.EQUALS;
        this.allowed = String(rawValue)
            .split(",")
            .map((s) => s.trim().toUpperCase())
            .filter(Boolean);
    }

    evaluate(context) {
        if (!context?.membershipType) return false;
        const actual = String(context.membershipType).trim().toUpperCase();
        if (this.operator === RuleOperator.EQUALS && this.allowed.length > 0) {
            return this.allowed[0] === actual;
        }
        return this.allowed.includes(actual);
    }

    describe() {
        return `membership ${this.operator} ${this.allowed.join(", ")}`;
    }
}

export class MinimumOrderRule extends TargetingRule {
    constructor(operator, rawValue) {
        super();
        this.operator = operator || RuleOperator.GTE;
        const parsed = Number(rawValue);
        if (rawValue === null || rawValue === undefined || String(rawValue).trim() === "" || Number.isNaN(parsed)) {
            throw new ValidationError("Minimum order threshold must be a valid number.");
        }
        if (parsed < 0) {
            throw new ValidationError("Minimum order threshold cannot be negative.");
        }
        this.threshold = parsed;
    }

    evaluate(context) {
        if (context?.orderAmount === null || context?.orderAmount === undefined) return false;
        const amount = Number(context.orderAmount);
        return this.operator === RuleOperator.GT ? amount > this.threshold : amount >= this.threshold;
    }

    describe() {
        const symbol = this.operator === RuleOperator.GT ? ">" : ">=";
        return `orderAmount ${symbol} ${this.threshold}`;
    }
}

export class LocationRule extends TargetingRule {
    constructor(operator, rawValue) {
        super();
        this.operator = operator || RuleOperator.IN;
        this.targetCities = String(rawValue)
            .split(",")
            .map((s) => s.trim().toLowerCase())
            .filter(Boolean);
    }

    evaluate(context) {
        if (!context?.city) return false;
        const actual = String(context.city).trim().toLowerCase();
        if (this.operator === RuleOperator.EQUALS && this.targetCities.length > 0) {
            return this.targetCities[0] === actual;
        }
        return this.targetCities.includes(actual);
    }

    describe() {
        return `city ${this.operator} [${this.targetCities.join(", ")}]`;
    }
}

export class PercentageRule extends TargetingRule {
    constructor(rawValue) {
        super();
        const parsed = Number.parseInt(String(rawValue).trim(), 10);
        if (Number.isNaN(parsed) || parsed < 0 || parsed > 100) {
            throw new ValidationError("Percentage rollout must be an integer between 0 and 100.");
        }
        this.percentage = parsed;
    }

    evaluate(context, flagKey) {
        if (this.percentage === 0) return false;
        if (!context?.customerId || !String(context.customerId).trim()) {
            // Safe unauthenticated policy: guests do not get unstable rollout buckets.
            return false;
        }
        if (this.percentage === 100) return true;
        return PercentageRule.computeBucket(String(context.customerId).trim(), flagKey) < this.percentage;
    }

    static computeBucket(customerId, flagKey) {
        const digest = crypto.createHash("sha256").update(`${customerId}:${flagKey}`).digest();
        const unsigned = digest.readUInt32BE(0);
        return unsigned % 100;
    }

    describe() {
        return `rollout ${this.percentage}%`;
    }
}

/**
 * Factory mapping JSON rule conditions to concrete TargetingRule instances.
 */
export function createRule(condition) {
    if (!condition || !condition.type) {
        throw new ValidationError("Rule condition type is required.");
    }
    if (condition.value === null || condition.value === undefined || !String(condition.value).trim()) {
        throw new ValidationError(`Rule condition value is required for ${condition.type}.`);
    }

    switch (condition.type) {
        case RuleType.MEMBERSHIP:
            return new MembershipRule(condition.operator, condition.value);
        case RuleType.MIN_ORDER_AMOUNT:
            return new MinimumOrderRule(condition.operator, condition.value);
        case RuleType.LOCATION:
            return new LocationRule(condition.operator, condition.value);
        case RuleType.PERCENTAGE:
            return new PercentageRule(condition.value);
        default:
            throw new ValidationError(`Unsupported rule type: ${condition.type}`);
    }
}
