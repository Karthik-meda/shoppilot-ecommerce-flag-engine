import { OrderStatus } from "../enums/constants.js";

/**
 * Snapshot of a purchased item so later product edits do not alter historical orders.
 */
export class OrderItem {
    constructor({ productId, productName, unitPrice, quantity }) {
        this.productId = productId;
        this.productName = productName;
        this.unitPrice = Math.round(Number(unitPrice) * 100) / 100;
        this.quantity = Number(quantity);
        this.lineTotal = Math.round(this.unitPrice * this.quantity * 100) / 100;
    }
}

/**
 * Persisted demo customer order with backend-calculated totals.
 */
export class Order {
    constructor({
        id,
        customerId,
        items = [],
        subtotal,
        deliveryFee,
        discount,
        total,
        paymentMethod,
        status = OrderStatus.PLACED,
        createdAt
    }) {
        this.id = id;
        this.customerId = customerId;
        this.items = items.map((item) => (item instanceof OrderItem ? item : new OrderItem(item)));
        this.subtotal = round2(subtotal);
        this.deliveryFee = round2(deliveryFee);
        this.discount = round2(discount);
        this.total = round2(total);
        this.paymentMethod = paymentMethod;
        this.status = status;
        this.createdAt = createdAt || new Date().toISOString();
    }
}

function round2(value) {
    return Math.round(Number(value) * 100) / 100;
}
