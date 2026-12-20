import path from "node:path";
import { Order } from "../models/Order.js";
import { BaseJsonRepository } from "./BaseJsonRepository.js";

export class OrderRepository extends BaseJsonRepository {
    constructor(dataDir, jsonStore) {
        super(path.join(dataDir, "orders.json"), jsonStore, (raw) => new Order(raw));
    }

    findAllNewestFirst() {
        return this.findAll().reverse();
    }

    findByCustomerId(customerId) {
        if (!customerId) return [];
        return this.findAllNewestFirst().filter((order) => order.customerId === customerId);
    }

    existsOrderWithProduct(productId) {
        return this.findAll().some((order) =>
            order.items.some((item) => item.productId === productId)
        );
    }
}
