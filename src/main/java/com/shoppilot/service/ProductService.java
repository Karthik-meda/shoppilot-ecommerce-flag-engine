package com.shoppilot.service;

import com.shoppilot.model.Product;
import com.shoppilot.repository.OrderRepository;
import com.shoppilot.repository.ProductRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class ProductService {

    public record DeleteResult(String id, String action, Product product) {
        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", id);
            map.put("action", action);
            map.put("product", product == null ? null : product.toMap());
            return map;
        }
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

    public List<Product> listAllProducts() {
        return productRepository.findAll();
    }

    public Product getProductById(String id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
    }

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

        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String cat = category == null ? "" : category.trim().toLowerCase(Locale.ROOT);

        List<Product> filtered = productRepository.findAvailable().stream()
                .filter(p -> q.isEmpty()
                        || p.getName().toLowerCase(Locale.ROOT).contains(q)
                        || p.getDescription().toLowerCase(Locale.ROOT).contains(q)
                        || p.getCategory().toLowerCase(Locale.ROOT).contains(q))
                .filter(p -> cat.isEmpty() || p.getCategory().toLowerCase(Locale.ROOT).equals(cat))
                .filter(p -> minPrice == null || p.getPrice().compareTo(minPrice) >= 0)
                .filter(p -> maxPrice == null || p.getPrice().compareTo(maxPrice) <= 0)
                .toList();

        if ("price_asc".equalsIgnoreCase(sort)) {
            return filtered.stream().sorted(Comparator.comparing(Product::getPrice)).toList();
        }
        if ("price_desc".equalsIgnoreCase(sort)) {
            return filtered.stream().sorted(Comparator.comparing(Product::getPrice).reversed()).toList();
        }
        return filtered;
    }

    public Product createProduct(
            String name,
            String description,
            String category,
            BigDecimal price,
            String imageUrl,
            Boolean available
    ) {
        String now = Instant.now().toString();
        Product product = new Product(
                "prod-" + UUID.randomUUID().toString().substring(0, 8),
                name,
                description,
                category,
                price,
                imageUrl,
                available == null || available,
                now,
                now
        );
        return productRepository.save(product);
    }

    public Product updateProduct(
            String id,
            String name,
            String description,
            String category,
            BigDecimal price,
            String imageUrl,
            Boolean available
    ) {
        Product existing = getProductById(id);
        boolean nextAvailable = available != null ? available : existing.isAvailable();
        existing.updateDetails(name, description, category, price, imageUrl, nextAvailable);
        return productRepository.save(existing);
    }

    public DeleteResult deleteOrDeactivateProduct(String id, boolean deactivateOnly) {
        Product existing = getProductById(id);
        boolean referenced = orderRepository != null && orderRepository.existsOrderWithProduct(existing.getId());

        if (deactivateOnly || referenced) {
            existing.updateDetails(
                    existing.getName(),
                    existing.getDescription(),
                    existing.getCategory(),
                    existing.getPrice(),
                    existing.getImageUrl(),
                    false
            );
            productRepository.save(existing);
            return new DeleteResult(existing.getId(), "deactivated", existing);
        }

        productRepository.deleteById(existing.getId());
        return new DeleteResult(existing.getId(), "deleted", null);
    }
}
