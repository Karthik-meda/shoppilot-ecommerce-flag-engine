package com.shoppilot.service;

import com.shoppilot.enums.UserRole;
import com.shoppilot.model.CartItem;
import com.shoppilot.model.Product;
import com.shoppilot.repository.CartRepository;
import com.shoppilot.repository.ProductRepository;
import com.shoppilot.service.AuthService.UserProfile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CartService {

    public static final BigDecimal STANDARD_DELIVERY_FEE = new BigDecimal("49.00");

    public record CartItemView(
            String productId,
            String name,
            String category,
            String imageUrl,
            BigDecimal unitPrice,
            int quantity,
            BigDecimal lineTotal,
            boolean available
    ) {
        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("productId", productId);
            map.put("name", name);
            map.put("category", category);
            map.put("imageUrl", imageUrl);
            map.put("unitPrice", unitPrice);
            map.put("quantity", quantity);
            map.put("lineTotal", lineTotal);
            map.put("available", available);
            return map;
        }
    }

    public record PricingSummary(
            BigDecimal subtotal,
            BigDecimal deliveryFee,
            BigDecimal discount,
            BigDecimal total,
            boolean freeDeliveryApplied
    ) {
    }

    public record CartView(
            List<CartItemView> items,
            int itemCount,
            BigDecimal subtotal,
            BigDecimal deliveryFee,
            BigDecimal discount,
            BigDecimal total,
            boolean hasUnavailableItems,
            boolean freeDeliveryApplied,
            boolean expressDeliveryEligible
    ) {
        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("items", items.stream().map(CartItemView::toMap).toList());
            map.put("itemCount", itemCount);
            map.put("subtotal", subtotal);
            map.put("deliveryFee", deliveryFee);
            map.put("discount", discount);
            map.put("total", total);
            map.put("hasUnavailableItems", hasUnavailableItems);
            map.put("freeDeliveryApplied", freeDeliveryApplied);
            map.put("expressDeliveryEligible", expressDeliveryEligible);
            return map;
        }
    }

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final FeatureFlagService featureFlagService;

    public CartService(CartRepository cartRepository, ProductRepository productRepository) {
        this(cartRepository, productRepository, null);
    }

    public CartService(CartRepository cartRepository, ProductRepository productRepository, FeatureFlagService featureFlagService) {
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.featureFlagService = featureFlagService;
    }

    public CartView getCart(UserProfile customer) {
        return buildCartView(customer, cartRepository.findByCustomerId(customer.id()));
    }

    public CartView addItem(UserProfile customer, String productId, int quantity) {
        if (productId == null || productId.isBlank()) throw new ValidationException("Product ID is required.");
        if (quantity <= 0) throw new ValidationException("Quantity must be at least 1.");

        Product product = requireAvailableProduct(productId.trim());
        List<CartItem> items = new ArrayList<>(cartRepository.findByCustomerId(customer.id()));

        boolean updated = false;
        for (CartItem item : items) {
            if (item.getProductId().equals(product.getId())) {
                item.setQuantity(item.getQuantity() + quantity);
                updated = true;
                break;
            }
        }
        if (!updated) {
            items.add(new CartItem(product.getId(), quantity));
        }

        cartRepository.saveCart(customer.id(), items);
        return buildCartView(customer, items);
    }

    public CartView updateItemQuantity(UserProfile customer, String productId, int quantity) {
        if (quantity <= 0) throw new ValidationException("Quantity must be at least 1.");

        Product product = requireAvailableProduct(productId);
        List<CartItem> items = new ArrayList<>(cartRepository.findByCustomerId(customer.id()));

        boolean found = false;
        for (CartItem item : items) {
            if (item.getProductId().equals(product.getId())) {
                item.setQuantity(quantity);
                found = true;
                break;
            }
        }
        if (!found) throw new ResourceNotFoundException("Product is not in your cart: " + product.getId());

        cartRepository.saveCart(customer.id(), items);
        return buildCartView(customer, items);
    }

    public CartView removeItem(UserProfile customer, String productId) {
        if (productId == null || productId.isBlank()) throw new ValidationException("Product ID is required.");
        String normalizedId = productId.trim();
        List<CartItem> items = new ArrayList<>(cartRepository.findByCustomerId(customer.id()));
        items.removeIf(item -> item.getProductId().equals(normalizedId));

        cartRepository.saveCart(customer.id(), items);
        return buildCartView(customer, items);
    }

    public PricingSummary calculatePricing(UserProfile customer, BigDecimal subtotal) {
        BigDecimal normalizedSubtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        if (normalizedSubtotal.compareTo(BigDecimal.ZERO) <= 0) {
            BigDecimal zero = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            return new PricingSummary(zero, zero, zero, zero, false);
        }

        boolean freeDelivery = featureFlagService != null
                && featureFlagService.isEnabledForUser("FREE_DELIVERY", customer, normalizedSubtotal);
        BigDecimal deliveryFee = freeDelivery
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : STANDARD_DELIVERY_FEE;
        BigDecimal discount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = normalizedSubtotal.add(deliveryFee).subtract(discount).max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);

        return new PricingSummary(normalizedSubtotal, deliveryFee, discount, total, freeDelivery);
    }

    private Product requireAvailableProduct(String productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        if (!product.isAvailable()) {
            throw new ValidationException("Product is currently unavailable: " + product.getName());
        }
        return product;
    }

    private CartView buildCartView(UserProfile customer, List<CartItem> items) {
        List<CartItemView> itemViews = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        int itemCount = 0;
        boolean hasUnavailable = false;

        for (CartItem item : items) {
            Product product = productRepository.findById(item.getProductId()).orElse(null);
            if (product == null) {
                hasUnavailable = true;
                continue;
            }
            if (!product.isAvailable()) {
                hasUnavailable = true;
            }
            BigDecimal lineTotal = product.getPrice()
                    .multiply(BigDecimal.valueOf(item.getQuantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            subtotal = subtotal.add(lineTotal);
            itemCount += item.getQuantity();

            itemViews.add(new CartItemView(
                    product.getId(),
                    product.getName(),
                    product.getCategory(),
                    product.getImageUrl(),
                    product.getPrice(),
                    item.getQuantity(),
                    lineTotal,
                    product.isAvailable()
            ));
        }

        PricingSummary pricing = calculatePricing(customer, subtotal);
        boolean expressEligible = featureFlagService != null
                && customer != null
                && customer.role() == UserRole.CUSTOMER
                && featureFlagService.isEnabledForUser("EXPRESS_DELIVERY", customer, subtotal);

        return new CartView(
                itemViews,
                itemCount,
                pricing.subtotal(),
                pricing.deliveryFee(),
                pricing.discount(),
                pricing.total(),
                hasUnavailable,
                pricing.freeDeliveryApplied(),
                expressEligible
        );
    }
}
