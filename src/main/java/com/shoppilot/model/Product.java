package com.shoppilot.model;

import com.shoppilot.service.ValidationException;
import com.shoppilot.util.JsonUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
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
        this.available = available;
        this.createdAt = Objects.requireNonNullElseGet(createdAt, () -> Instant.now().toString());
        this.updatedAt = Objects.requireNonNullElse(updatedAt, this.createdAt);
    }

    public static Product fromMap(Map<String, Object> map) {
        return new Product(
                JsonUtil.asString(map.get("id")),
                JsonUtil.asString(map.get("name")),
                JsonUtil.asString(map.get("description")),
                JsonUtil.asString(map.get("category")),
                JsonUtil.asBigDecimal(map.get("price")),
                JsonUtil.asString(map.get("imageUrl")),
                JsonUtil.asBoolean(map.get("available"), true),
                JsonUtil.asString(map.get("createdAt")),
                JsonUtil.asString(map.get("updatedAt"))
        );
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("name", name);
        map.put("description", description);
        map.put("category", category);
        map.put("price", price);
        map.put("imageUrl", imageUrl);
        map.put("available", available);
        map.put("createdAt", createdAt);
        map.put("updatedAt", updatedAt);
        return map;
    }

    public String getId() { return id; }

    public void setId(String id) {
        if (id == null || id.isBlank()) throw new ValidationException("Product ID is required.");
        this.id = id.trim();
    }

    public String getName() { return name; }

    public void setName(String name) {
        if (name == null || name.isBlank()) throw new ValidationException("Product name is required.");
        this.name = name.trim();
    }

    public String getDescription() { return description; }

    public void setDescription(String description) {
        this.description = description == null ? "" : description.trim();
    }

    public String getCategory() { return category; }

    public void setCategory(String category) {
        if (category == null || category.isBlank()) throw new ValidationException("Product category is required.");
        this.category = category.trim();
    }

    public BigDecimal getPrice() { return price; }

    public void setPrice(BigDecimal price) {
        if (price == null) throw new ValidationException("Product price is required.");
        if (price.compareTo(BigDecimal.ZERO) < 0) throw new ValidationException("Product price cannot be negative.");
        this.price = price.setScale(2, RoundingMode.HALF_UP);
    }

    public String getImageUrl() { return imageUrl; }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = (imageUrl == null || imageUrl.isBlank()) ? null : imageUrl.trim();
    }

    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }

    public String getCreatedAt() { return createdAt; }
    public String getUpdatedAt() { return updatedAt; }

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
