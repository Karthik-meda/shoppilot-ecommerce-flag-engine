package com.shoppilot.controller;

import com.shoppilot.http.HttpContext;
import com.shoppilot.http.SimpleHttpServer;
import com.shoppilot.model.Product;
import com.shoppilot.service.ProductService;
import com.shoppilot.service.ProductService.DeleteResult;
import com.shoppilot.service.ValidationException;
import com.shoppilot.util.JsonUtil;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    public void registerRoutes(SimpleHttpServer server) {
        server.get("/api/products/search", this::searchProducts);
        server.get("/api/products", this::searchProducts);
        server.get("/api/products/{id}", this::getProductById);

        server.get("/api/admin/products", this::listAllProducts);
        server.post("/api/admin/products", this::createProduct);
        server.put("/api/admin/products/{id}", this::updateProduct);
        server.delete("/api/admin/products/{id}", this::deleteProduct);
    }

    private void searchProducts(HttpContext ctx) throws IOException {
        BigDecimal minPrice = parseOptionalDecimal(ctx.queryParam("minPrice"), "minPrice");
        BigDecimal maxPrice = parseOptionalDecimal(ctx.queryParam("maxPrice"), "maxPrice");
        List<Product> products = productService.searchAvailableProducts(
                ctx.queryParam("q"),
                ctx.queryParam("category"),
                minPrice,
                maxPrice,
                ctx.queryParam("sort")
        );
        ctx.status(200).json(products.stream().map(Product::toMap).toList());
    }

    private void getProductById(HttpContext ctx) throws IOException {
        Product product = productService.getProductById(ctx.pathParam("id"));
        ctx.status(200).json(product.toMap());
    }

    private void listAllProducts(HttpContext ctx) throws IOException {
        List<Product> products = productService.listAllProducts();
        ctx.status(200).json(products.stream().map(Product::toMap).toList());
    }

    private void createProduct(HttpContext ctx) throws IOException {
        Map<String, Object> body = ctx.bodyAsMap();
        Product created = productService.createProduct(
                JsonUtil.asString(body.get("name")),
                JsonUtil.asString(body.get("description")),
                JsonUtil.asString(body.get("category")),
                parseBodyPrice(body.get("price")),
                JsonUtil.asString(body.get("imageUrl")),
                body.containsKey("available") && body.get("available") != null
                        ? JsonUtil.asBoolean(body.get("available"), true)
                        : null
        );
        ctx.status(201).json(created.toMap());
    }

    private void updateProduct(HttpContext ctx) throws IOException {
        Map<String, Object> body = ctx.bodyAsMap();
        Product updated = productService.updateProduct(
                ctx.pathParam("id"),
                JsonUtil.asString(body.get("name")),
                JsonUtil.asString(body.get("description")),
                JsonUtil.asString(body.get("category")),
                parseBodyPrice(body.get("price")),
                JsonUtil.asString(body.get("imageUrl")),
                body.containsKey("available") && body.get("available") != null
                        ? JsonUtil.asBoolean(body.get("available"), true)
                        : null
        );
        ctx.status(200).json(updated.toMap());
    }

    private void deleteProduct(HttpContext ctx) throws IOException {
        boolean deactivateOnly = "true".equalsIgnoreCase(ctx.queryParam("deactivate"));
        DeleteResult result = productService.deleteOrDeactivateProduct(ctx.pathParam("id"), deactivateOnly);
        ctx.status(200).json(result.toMap());
    }

    private static BigDecimal parseBodyPrice(Object raw) {
        try {
            return JsonUtil.asBigDecimal(raw);
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Product price must be a valid number.");
        }
    }

    private static BigDecimal parseOptionalDecimal(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException("Invalid numeric value for " + fieldName + ".");
        }
    }
}
