package com.shoppilot.service;

import com.shoppilot.model.Product;
import com.shoppilot.repository.ProductRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Business logic for catalogue browsing and admin product management.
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

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public List<Product> listAvailableProducts() {
        return productRepository.findAvailable();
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
     * Deletes a product permanently or marks it unavailable when deactivateOnly is true.
     */
    public DeleteResult deleteOrDeactivateProduct(String id, boolean deactivateOnly) {
        Product existing = getProductById(id);

        if (deactivateOnly) {
            existing.setAvailable(false);
            existing.setUpdatedAt(Instant.now().toString());
            productRepository.save(existing);
            return new DeleteResult(existing.getId(), "deactivated", existing);
        }

        productRepository.deleteById(existing.getId());
        return new DeleteResult(existing.getId(), "deleted", null);
    }
}
