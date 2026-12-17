package com.shoppilot.model;

import com.shoppilot.service.ValidationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;

/**
 * Domain model representing a product in the ShopPilot catalogue.
 */
public class Product {

    private String id;
    private String name;
    private String description;
    private String category;
    private BigDecimal price;
    private String imageUrl;
    private boolean available;
    private String createdAt;
    private String updatedAt;

    /** Default constructor required for Jackson deserialization. */
    public Product() {
    }

    public Product(
            String id,
            String name,
            String description,
            String category,
            BigDecimal price,
            String imageUrl,
            boolean available,
            String createdAt,
            String updatedAt
    ) {
        setId(id);
        setName(name);
        setDescription(description);
        setCategory(category);
        setPrice(price);
        setImageUrl(imageUrl);
        setAvailable(available);
        this.createdAt = Objects.requireNonNullElseGet(createdAt, () -> Instant.now().toString());
        this.updatedAt = Objects.requireNonNullElse(updatedAt, this.createdAt);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        if (id == null || id.isBlank()) {
            throw new ValidationException("Product ID is required.");
        }
        this.id = id.trim();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Product name is required.");
        }
        this.name = name.trim();
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description == null ? "" : description.trim();
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        if (category == null || category.isBlank()) {
            throw new ValidationException("Product category is required.");
        }
        this.category = category.trim();
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        if (price == null) {
            throw new ValidationException("Product price is required.");
        }
        if (price.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("Product price cannot be negative.");
        }
        this.price = price.setScale(2, RoundingMode.HALF_UP);
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = (imageUrl == null || imageUrl.isBlank()) ? null : imageUrl.trim();
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }

    /**
     * Updates mutable product attributes and refreshes the update timestamp.
     */
    public void updateDetails(
            String name,
            String description,
            String category,
            BigDecimal price,
            String imageUrl,
            boolean available
    ) {
        setName(name);
        setDescription(description);
        setCategory(category);
        setPrice(price);
        setImageUrl(imageUrl);
        setAvailable(available);
        this.updatedAt = Instant.now().toString();
    }
}
