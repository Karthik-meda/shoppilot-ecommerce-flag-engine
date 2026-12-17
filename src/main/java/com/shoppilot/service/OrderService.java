package com.shoppilot.service;

import com.shoppilot.enums.OrderStatus;
import com.shoppilot.enums.UserRole;
import com.shoppilot.model.CartItem;
import com.shoppilot.model.Order;
import com.shoppilot.model.OrderItem;
import com.shoppilot.model.Product;
import com.shoppilot.repository.CartRepository;
import com.shoppilot.repository.OrderRepository;
import com.shoppilot.repository.ProductRepository;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.CartService.PricingSummary;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Handles demo order checkout, backend total recalculation, and order ownership checks.
 */
public class OrderService {

    public static final String DEMO_PAYMENT_METHOD = "Pay on demo order";
    public static final String BETA_DEMO_PAYMENT_METHOD = "Pay on Demo UPI (Beta)";

    public record PlaceOrderRequest(String paymentMethod) {
    }

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final CartService cartService;
    private final FeatureFlagService featureFlagService;

    public OrderService(
            OrderRepository orderRepository,
            CartRepository cartRepository,
            ProductRepository productRepository,
            CartService cartService
    ) {
        this(orderRepository, cartRepository, productRepository, cartService, null);
    }

    public OrderService(
            OrderRepository orderRepository,
            CartRepository cartRepository,
            ProductRepository productRepository,
            CartService cartService,
            FeatureFlagService featureFlagService
    ) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.cartService = cartService;
        this.featureFlagService = featureFlagService;
    }

    /**
     * Converts the authenticated customer's cart into a persisted demo order,
     * recalculating all prices, fees, and totals strictly on the backend.
     */
    public Order placeDemoOrder(UserProfile customer) {
        return placeDemoOrder(customer, null);
    }

    public Order placeDemoOrder(UserProfile customer, PlaceOrderRequest request) {
        List<CartItem> cartItems = cartRepository.findByCustomerId(customer.id());
        if (cartItems.isEmpty()) {
            throw new ValidationException("Cannot place order with an empty cart.");
        }

        List<OrderItem> orderItems = new ArrayList<>(cartItems.size());
        BigDecimal subtotal = BigDecimal.ZERO;

        for (CartItem cartItem : cartItems) {
            Product product = productRepository.findById(cartItem.getProductId())
                    .orElseThrow(() -> new ValidationException(
                            "One or more products in your cart no longer exist."
                    ));
            if (!product.isAvailable()) {
                throw new ValidationException(
                        "Product '" + product.getName() + "' is unavailable. Remove it before checkout."
                );
            }

            OrderItem orderItem = new OrderItem(
                    product.getId(),
                    product.getName(),
                    product.getPrice(),
                    cartItem.getQuantity()
            );
            orderItems.add(orderItem);
            subtotal = subtotal.add(orderItem.getLineTotal());
        }

        PricingSummary pricing = cartService.calculatePricing(customer, subtotal);
        String paymentMethod = resolveDemoPaymentMethod(customer, subtotal, request);
        String orderId = "ord-" + UUID.randomUUID().toString().substring(0, 8);
        String now = Instant.now().toString();

        Order order = new Order(
                orderId,
                customer.id(),
                orderItems,
                pricing.subtotal(),
                pricing.deliveryFee(),
                pricing.discount(),
                pricing.total(),
                paymentMethod,
                OrderStatus.PLACED,
                now
        );

        orderRepository.save(order);
        cartRepository.clearCart(customer.id());
        return order;
    }

    private String resolveDemoPaymentMethod(
            UserProfile customer,
            BigDecimal subtotal,
            PlaceOrderRequest request
    ) {
        if (request != null && BETA_DEMO_PAYMENT_METHOD.equals(request.paymentMethod())) {
            boolean betaEnabled = featureFlagService != null
                    && featureFlagService.isEnabledForUser("NEW_PAYMENT_OPTION", customer, subtotal);
            if (!betaEnabled) {
                throw new ValidationException("The selected demo payment option is currently disabled.");
            }
            return BETA_DEMO_PAYMENT_METHOD;
        }
        return DEMO_PAYMENT_METHOD;
    }

    public List<Order> listOrdersForCustomer(UserProfile customer) {
        return orderRepository.findByCustomerId(customer.id());
    }

    public Order getOrderById(String orderId, UserProfile requester) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));

        boolean isOwner = order.getCustomerId().equals(requester.id());
        boolean isAdmin = requester.role() == UserRole.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new ForbiddenException("You do not have permission to view this order.");
        }

        return order;
    }
}
