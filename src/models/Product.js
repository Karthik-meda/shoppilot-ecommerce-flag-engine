import { ValidationError } from "../utils/errors.js";

/**
 * Domain model encapsulating product fields and business invariants.
 */
export class Product {
    #id;
    #name;
    #description;
    #category;
    #price;
    #imageUrl;
    #available;
    #createdAt;
    #updatedAt;

    constructor({ id, name, description = "", category, price, imageUrl = null, available = true, createdAt, updatedAt }) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = category;
        this.price = price;
        this.imageUrl = imageUrl;
        this.available = Boolean(available);
        this.#createdAt = createdAt || new Date().toISOString();
        this.#updatedAt = updatedAt || this.#createdAt;
    }

    get id() { return this.#id; }
    set id(val) {
        if (!val || !String(val).trim()) throw new ValidationError("Product ID is required.");
        this.#id = String(val).trim();
    }

    get name() { return this.#name; }
    set name(val) {
        if (!val || !String(val).trim()) throw new ValidationError("Product name is required.");
        this.#name = String(val).trim();
    }

    get description() { return this.#description; }
    set description(val) {
        this.#description = val == null ? "" : String(val).trim();
    }

    get category() { return this.#category; }
    set category(val) {
        if (!val || !String(val).trim()) throw new ValidationError("Product category is required.");
        this.#category = String(val).trim();
    }

    get price() { return this.#price; }
    set price(val) {
        const numeric = Number(val);
        if (val === null || val === undefined || val === "" || Number.isNaN(numeric)) {
            throw new ValidationError("Product price is required.");
        }
        if (numeric < 0) {
            throw new ValidationError("Product price cannot be negative.");
        }
        this.#price = Math.round(numeric * 100) / 100;
    }

    get imageUrl() { return this.#imageUrl; }
    set imageUrl(val) {
        this.#imageUrl = val && String(val).trim() ? String(val).trim() : null;
    }

    get available() { return this.#available; }
    set available(val) {
        this.#available = Boolean(val);
    }

    get createdAt() { return this.#createdAt; }
    get updatedAt() { return this.#updatedAt; }

    updateDetails({ name, description, category, price, imageUrl, available }) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.price = price;
        this.imageUrl = imageUrl;
        this.available = available;
        this.#updatedAt = new Date().toISOString();
    }

    toJSON() {
        return {
            id: this.#id,
            name: this.#name,
            description: this.#description,
            category: this.#category,
            price: this.#price,
            imageUrl: this.#imageUrl,
            available: this.#available,
            createdAt: this.#createdAt,
            updatedAt: this.#updatedAt
        };
    }
}
