import path from "node:path";
import { BaseJsonRepository } from "./BaseJsonRepository.js";

export class CartRepository extends BaseJsonRepository {
    constructor(dataDir, jsonStore) {
        super(
            path.join(dataDir, "carts.json"),
            jsonStore,
            (raw) => ({ customerId: raw.customerId, items: Array.isArray(raw.items) ? raw.items : [] }),
            (cart) => cart.customerId
        );
    }

    findByCustomerId(customerId) {
        const cart = this.findById(customerId);
        return cart ? cart.items.map((item) => ({ ...item })) : [];
    }

    saveCart(customerId, items) {
        if (!items || items.length === 0) {
            this.deleteById(customerId);
            return;
        }
        this.save({ customerId, items: items.map((item) => ({ ...item })) });
    }

    clearCart(customerId) {
        this.deleteById(customerId);
    }
}
