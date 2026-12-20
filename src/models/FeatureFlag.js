import { LogicalOperator } from "../enums/constants.js";
import { ValidationError } from "../utils/errors.js";

/**
 * Domain entity representing a dynamic feature flag and its JSON rule configuration.
 */
export class FeatureFlag {
    #id;
    #key;
    #name;
    #description;
    #enabled;
    #ruleConfig;
    #updatedAt;
    #updatedBy;

    constructor({ id, key, name, description = "", enabled = true, ruleConfig, updatedAt, updatedBy = "system" }) {
        if (!id || !String(id).trim()) throw new ValidationError("Flag ID is required.");
        this.#id = String(id).trim();
        this.key = key;
        this.name = name;
        this.description = description;
        this.enabled = Boolean(enabled);
        this.ruleConfig = ruleConfig;
        this.#updatedAt = updatedAt || new Date().toISOString();
        this.#updatedBy = updatedBy || "system";
    }

    get id() { return this.#id; }

    get key() { return this.#key; }
    set key(val) {
        if (!val || !String(val).trim()) throw new ValidationError("Flag key is required.");
        const normalized = String(val).trim().toUpperCase();
        if (!/^[A-Z0-9_]+$/.test(normalized)) {
            throw new ValidationError("Flag key may contain only uppercase letters, digits, and underscores.");
        }
        this.#key = normalized;
    }

    get name() { return this.#name; }
    set name(val) {
        if (!val || !String(val).trim()) throw new ValidationError("Flag name is required.");
        this.#name = String(val).trim();
    }

    get description() { return this.#description; }
    set description(val) {
        this.#description = val == null ? "" : String(val).trim();
    }

    get enabled() { return this.#enabled; }
    set enabled(val) {
        this.#enabled = Boolean(val);
    }

    get ruleConfig() { return this.#ruleConfig; }
    set ruleConfig(val) {
        const cfg = val || {};
        this.#ruleConfig = {
            operator: cfg.operator === LogicalOperator.OR ? LogicalOperator.OR : LogicalOperator.AND,
            conditions: Array.isArray(cfg.conditions) ? cfg.conditions : [],
            groups: Array.isArray(cfg.groups) ? cfg.groups : []
        };
    }

    get updatedAt() { return this.#updatedAt; }
    get updatedBy() { return this.#updatedBy; }

    touch(actorId) {
        this.#updatedAt = new Date().toISOString();
        this.#updatedBy = actorId || "system";
    }

    toJSON() {
        return {
            id: this.#id,
            key: this.#key,
            name: this.#name,
            description: this.#description,
            enabled: this.#enabled,
            ruleConfig: this.#ruleConfig,
            updatedAt: this.#updatedAt,
            updatedBy: this.#updatedBy
        };
    }
}
