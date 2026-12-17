package com.shoppilot.service;

import com.shoppilot.model.Product;
import com.shoppilot.repository.OrderRepository;
import com.shoppilot.repository.ProductRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Business logic for catalogue browsing, search/filtering, and admin product management.
 */
public class ProductService {

    /** Request payload for creating or updating a product. */
    public record ProductRequest(
            String name,
            String description,
            String category,
            BigDecimal price,
            String imageUrl,
            Boolean available
    ) {
    }

    /** Result returned after deleting or deactivating a product. */
    public record DeleteResult(String id, String action, Product product) {
    }

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    public ProductService(ProductRepository productRepository) {
        this(productRepository, null);
    }

    public ProductService(ProductRepository productRepository, OrderRepository orderRepository) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
    }

    public List<Product> listAvailableProducts() {
        return productRepository.findAvailable();
    }

    /**
     * Searches available products using case-insensitive partial matching and optional category/price/sort filters.
     */
    public List<Product> searchAvailableProducts(
            String query,
            String category,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String sort
    ) {
        if (minPrice != null && minPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("Minimum price filter cannot be negative.");
        }
        if (maxPrice != null && maxPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("Maximum price filter cannot be negative.");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new ValidationException("Minimum price cannot exceed maximum price.");
        }

        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String normalizedCategory = category == null ? "" : category.trim().toLowerCase(Locale.ROOT);

        List<Product> filtered = productRepository.findAvailable().stream()
                .filter(product -> matchesQuery(product, normalizedQuery))
                .filter(product -> normalizedCategory.isEmpty()
                        || product.getCategory().toLowerCase(Locale.ROOT).equals(normalizedCategory))
                .filter(product -> minPrice == null || product.getPrice().compareTo(minPrice) >= 0)
                .filter(product -> maxPrice == null || product.getPrice().compareTo(maxPrice) <= 0)
                .toList();

        if ("price_asc".equalsIgnoreCase(sort)) {
            return filtered.stream().sorted(Comparator.comparing(Product::getPrice)).toList();
        }
        if ("price_desc".equalsIgnoreCase(sort)) {
            return filtered.stream().sorted(Comparator.comparing(Product::getPrice).reversed()).toList();
        }
        return filtered;
    }

    private static boolean matchesQuery(Product product, String normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            return true;
        }
        return product.getName().toLowerCase(Locale.ROOT).contains(normalizedQuery)
                || product.getDescription().toLowerCase(Locale.ROOT).contains(normalizedQuery)
                || product.getCategory().toLowerCase(Locale.ROOT).contains(normalizedQuery);
    }

    public List<Product> listAllProducts() {
        return productRepository.findAll();
    }

    public Product getProductById(String id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
    }

    public Product createProduct(ProductRequest request) {
        if (request == null) {
            throw new ValidationException("Product payload is required.");
        }

        String now = Instant.now().toString();
        String id = "prod-" + UUID.randomUUID().toString().substring(0, 8);
        boolean available = request.available() == null || request.available();

        Product product = new Product(
                id,
                request.name(),
                request.description(),
                request.category(),
                request.price(),
                request.imageUrl(),
                available,
                now,
                now
        );

        return productRepository.save(product);
    }

    public Product updateProduct(String id, ProductRequest request) {
        if (request == null) {
            throw new ValidationException("Product payload is required.");
        }

        Product existing = getProductById(id);
        boolean available = request.available() != null ? request.available() : existing.isAvailable();

        existing.updateDetails(
                request.name(),
                request.description(),
                request.category(),
                request.price(),
                request.imageUrl(),
                available
        );

        return productRepository.save(existing);
    }

    /**
     * Deletes a product permanently or marks it unavailable when deactivateOnly is true
     * or when existing orders reference the product.
     */
    public DeleteResult deleteOrDeactivateProduct(String id, boolean deactivateOnly) {
        Product existing = getProductById(id);
        boolean referencedInOrders = orderRepository != null && orderRepository.existsOrderWithProduct(existing.getId());

        if (deactivateOnly || referencedInOrders) {
            existing.setAvailable(false);
            existing.setUpdatedAt(Instant.now().toString());
            productRepository.save(existing);
            return new DeleteResult(existing.getId(), "deactivated", existing);
        }

        productRepository.deleteById(existing.getId());
        return new DeleteResult(existing.getId(), "deleted", null);
    }
}
