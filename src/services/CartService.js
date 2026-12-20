import { UserRole } from "../enums/constants.js";
import { NotFoundError, ValidationError } from "../utils/errors.js";

export const STANDARD_DELIVERY_FEE = 49.0;

export class CartService {
    constructor(cartRepository, productRepository, featureFlagService = null) {
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.featureFlagService = featureFlagService;
    }

    getCart(customer) {
        const storedItems = this.cartRepository.findByCustomerId(customer.id);
        return this.buildCartView(customer, storedItems);
    }

    addItem(customer, { productId, quantity } = {}) {
        if (!productId || !String(productId).trim()) {
            throw new ValidationError("Product ID is required.");
        }
        const qty = Number(quantity);
        if (!Number.isInteger(qty) || qty <= 0) {
            throw new ValidationError("Quantity must be at least 1.");
        }

        const product = this.requireAvailableProduct(String(productId).trim());
        const items = this.cartRepository.findByCustomerId(customer.id);

        const existing = items.find((item) => item.productId === product.id);
        if (existing) {
            existing.quantity += qty;
        } else {
            items.push({ productId: product.id, quantity: qty });
        }

        this.cartRepository.saveCart(customer.id, items);
        return this.buildCartView(customer, items);
    }

    updateItemQuantity(customer, productId, { quantity } = {}) {
        const qty = Number(quantity);
        if (!Number.isInteger(qty) || qty <= 0) {
            throw new ValidationError("Quantity must be at least 1.");
        }

        const product = this.requireAvailableProduct(String(productId).trim());
        const items = this.cartRepository.findByCustomerId(customer.id);
        const existing = items.find((item) => item.productId === product.id);
        if (!existing) {
            throw new NotFoundError(`Product is not in your cart: ${product.id}`);
        }

        existing.quantity = qty;
        this.cartRepository.saveCart(customer.id, items);
        return this.buildCartView(customer, items);
    }

    removeItem(customer, productId) {
        if (!productId || !String(productId).trim()) {
            throw new ValidationError("Product ID is required.");
        }
        const normalizedId = String(productId).trim();
        const items = this.cartRepository.findByCustomerId(customer.id)
            .filter((item) => item.productId !== normalizedId);

        this.cartRepository.saveCart(customer.id, items);
        return this.buildCartView(customer, items);
    }

    calculatePricing(customer, subtotal) {
        const normalizedSubtotal = round2(subtotal);
        if (normalizedSubtotal <= 0) {
            return { subtotal: 0, deliveryFee: 0, discount: 0, total: 0, freeDeliveryApplied: false };
        }

        const freeDeliveryApplied = Boolean(
            this.featureFlagService &&
            this.featureFlagService.isEnabledForUser("FREE_DELIVERY", customer, normalizedSubtotal)
        );
        const deliveryFee = freeDeliveryApplied ? 0 : STANDARD_DELIVERY_FEE;
        const discount = 0;
        const total = round2(Math.max(0, normalizedSubtotal + deliveryFee - discount));

        return { subtotal: normalizedSubtotal, deliveryFee, discount, total, freeDeliveryApplied };
    }

    requireAvailableProduct(productId) {
        const product = this.productRepository.findById(productId);
        if (!product) {
            throw new NotFoundError(`Product not found: ${productId}`);
        }
        if (!product.available) {
            throw new ValidationError(`Product is currently unavailable: ${product.name}`);
        }
        return product;
    }

    buildCartView(customer, items) {
        const itemViews = [];
        let subtotal = 0;
        let itemCount = 0;
        let hasUnavailableItems = false;

        for (const item of items) {
            const product = this.productRepository.findById(item.productId);
            if (!product) {
                hasUnavailableItems = true;
                continue;
            }
            if (!product.available) {
                hasUnavailableItems = true;
            }

            const lineTotal = round2(product.price * item.quantity);
            subtotal = round2(subtotal + lineTotal);
            itemCount += item.quantity;

            itemViews.push({
                productId: product.id,
                name: product.name,
                category: product.category,
                imageUrl: product.imageUrl,
                unitPrice: product.price,
                quantity: item.quantity,
                lineTotal,
                available: product.available
            });
        }

        const pricing = this.calculatePricing(customer, subtotal);
        const expressDeliveryEligible = Boolean(
            this.featureFlagService &&
            customer &&
            customer.role === UserRole.CUSTOMER &&
            this.featureFlagService.isEnabledForUser("EXPRESS_DELIVERY", customer, subtotal)
        );

        return {
            items: itemViews,
            itemCount,
            subtotal: pricing.subtotal,
            deliveryFee: pricing.deliveryFee,
            discount: pricing.discount,
            total: pricing.total,
            hasUnavailableItems,
            freeDeliveryApplied: pricing.freeDeliveryApplied,
            expressDeliveryEligible
        };
    }
}

function round2(value) {
    return Math.round(Number(value) * 100) / 100;
}
