import { UserRole } from "../enums/constants.js";
import { ValidationError } from "../utils/errors.js";

/**
 * Domain entity representing a customer or seeded administrator.
 * Use toProfile() for all HTTP responses so passwordHash is never exposed.
 */
export class User {
    #id;
    #displayName;
    #emailOrUserId;
    #passwordHash;
    #role;
    #membershipType;
    #city;
    #createdAt;
    #active;

    constructor({
        id,
        displayName,
        emailOrUserId,
        passwordHash,
        role = UserRole.CUSTOMER,
        membershipType = null,
        city = null,
        createdAt,
        active = true
    }) {
        if (!id || !String(id).trim()) throw new ValidationError("User ID is required.");
        if (!displayName || !String(displayName).trim()) throw new ValidationError("Display name is required.");
        if (!emailOrUserId || !String(emailOrUserId).trim()) throw new ValidationError("Email or user ID is required.");
        if (!passwordHash || !String(passwordHash).trim()) throw new ValidationError("Password hash is required.");

        this.#id = String(id).trim();
        this.#displayName = String(displayName).trim();
        this.#emailOrUserId = String(emailOrUserId).trim();
        this.#passwordHash = String(passwordHash);
        this.#role = Object.values(UserRole).includes(role) ? role : UserRole.CUSTOMER;
        this.#membershipType = membershipType && String(membershipType).trim() ? String(membershipType).trim() : null;
        this.#city = city && String(city).trim() ? String(city).trim() : null;
        this.#createdAt = createdAt || new Date().toISOString();
        this.#active = Boolean(active);
    }

    get id() { return this.#id; }
    get displayName() { return this.#displayName; }
    get emailOrUserId() { return this.#emailOrUserId; }
    get passwordHash() { return this.#passwordHash; }
    set passwordHash(val) { this.#passwordHash = String(val); }
    get role() { return this.#role; }
    get membershipType() { return this.#membershipType; }
    get city() { return this.#city; }
    get createdAt() { return this.#createdAt; }
    get active() { return this.#active; }

    /** Public user DTO without passwordHash. */
    toProfile() {
        return {
            id: this.#id,
            displayName: this.#displayName,
            emailOrUserId: this.#emailOrUserId,
            role: this.#role,
            membershipType: this.#membershipType,
            city: this.#city,
            createdAt: this.#createdAt,
            active: this.#active
        };
    }

    toJSON() {
        return {
            ...this.toProfile(),
            passwordHash: this.#passwordHash
        };
    }
}
