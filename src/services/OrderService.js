import crypto from "node:crypto";
import { OrderStatus, UserRole } from "../enums/constants.js";
import { Order, OrderItem } from "../models/Order.js";
import { ForbiddenError, NotFoundError, ValidationError } from "../utils/errors.js";

export const DEMO_PAYMENT_METHOD = "Pay on demo order";
export const BETA_DEMO_PAYMENT_METHOD = "Pay on Demo UPI (Beta)";

export class OrderService {
    constructor(orderRepository, cartRepository, productRepository, cartService, featureFlagService = null) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.cartService = cartService;
        this.featureFlagService = featureFlagService;
    }

    placeDemoOrder(customer, request = null) {
        const cartItems = this.cartRepository.findByCustomerId(customer.id);
        if (cartItems.length === 0) {
            throw new ValidationError("Cannot place order with an empty cart.");
        }

        const orderItems = [];
        let subtotal = 0;

        for (const cartItem of cartItems) {
            const product = this.productRepository.findById(cartItem.productId);
            if (!product) {
                throw new ValidationError("One or more products in your cart no longer exist.");
            }
            if (!product.available) {
                throw new ValidationError(`Product '${product.name}' is unavailable. Remove it before checkout.`);
            }

            const orderItem = new OrderItem({
                productId: product.id,
                productName: product.name,
                unitPrice: product.price,
                quantity: cartItem.quantity
            });
            orderItems.push(orderItem);
            subtotal = Math.round((subtotal + orderItem.lineTotal) * 100) / 100;
        }

        const pricing = this.cartService.calculatePricing(customer, subtotal);
        const paymentMethod = this.resolvePaymentMethod(customer, subtotal, request);

        const order = new Order({
            id: `ord-${crypto.randomUUID().slice(0, 8)}`,
            customerId: customer.id,
            items: orderItems,
            subtotal: pricing.subtotal,
            deliveryFee: pricing.deliveryFee,
            discount: pricing.discount,
            total: pricing.total,
            paymentMethod,
            status: OrderStatus.PLACED,
            createdAt: new Date().toISOString()
        });

        this.orderRepository.save(order);
        this.cartRepository.clearCart(customer.id);
        return order;
    }

    resolvePaymentMethod(customer, subtotal, request) {
        if (request?.paymentMethod === BETA_DEMO_PAYMENT_METHOD) {
            const betaEnabled = Boolean(
                this.featureFlagService &&
                this.featureFlagService.isEnabledForUser("NEW_PAYMENT_OPTION", customer, subtotal)
            );
            if (!betaEnabled) {
                throw new ValidationError("The selected demo payment option is currently disabled.");
            }
            return BETA_DEMO_PAYMENT_METHOD;
        }
        return DEMO_PAYMENT_METHOD;
    }

    listOrdersForCustomer(customer) {
        return this.orderRepository.findByCustomerId(customer.id);
    }

    getOrderById(orderId, requester) {
        const order = this.orderRepository.findById(orderId);
        if (!order) {
            throw new NotFoundError(`Order not found: ${orderId}`);
        }

        const isOwner = order.customerId === requester.id;
        const isAdmin = requester.role === UserRole.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new ForbiddenError("You do not have permission to view this order.");
        }
        return order;
    }
}
