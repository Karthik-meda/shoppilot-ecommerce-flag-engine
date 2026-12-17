package com.shoppilot.controller;

import com.shoppilot.model.Product;
import com.shoppilot.service.ProductService;
import com.shoppilot.service.ProductService.DeleteResult;
import com.shoppilot.service.ProductService.ProductRequest;
import com.shoppilot.service.ValidationException;
import io.javalin.Javalin;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.util.List;

/**
 * REST endpoints for customer product browsing, search/filtering, and admin product management.
 */
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    public void registerRoutes(Javalin app) {
        app.get("/api/products/search", this::searchProducts);
        app.get("/api/products", this::listOrFilterProducts);
        app.get("/api/products/{id}", this::getProductById);

        app.get("/api/admin/products", this::listAllProducts);
        app.post("/api/admin/products", this::createProduct);
        app.put("/api/admin/products/{id}", this::updateProduct);
        app.delete("/api/admin/products/{id}", this::deleteProduct);
    }

    private void listOrFilterProducts(Context ctx) {
        searchProducts(ctx);
    }

    private void searchProducts(Context ctx) {
        String query = ctx.queryParam("q");
        String category = ctx.queryParam("category");
        BigDecimal minPrice = parseOptionalDecimal(ctx.queryParam("minPrice"), "minPrice");
        BigDecimal maxPrice = parseOptionalDecimal(ctx.queryParam("maxPrice"), "maxPrice");
        String sort = ctx.queryParam("sort");

        List<Product> products = productService.searchAvailableProducts(
                query, category, minPrice, maxPrice, sort
        );
        ctx.status(200).json(products);
    }

    private static BigDecimal parseOptionalDecimal(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException("Invalid numeric value for " + fieldName + ".");
        }
    }

    private void getProductById(Context ctx) {
        String id = ctx.pathParam("id");
        Product product = productService.getProductById(id);
        ctx.status(200).json(product);
    }

    private void listAllProducts(Context ctx) {
        List<Product> products = productService.listAllProducts();
        ctx.status(200).json(products);
    }

    private void createProduct(Context ctx) {
        ProductRequest request = parseBody(ctx);
        Product created = productService.createProduct(request);
        ctx.status(201).json(created);
    }

    private void updateProduct(Context ctx) {
        String id = ctx.pathParam("id");
        ProductRequest request = parseBody(ctx);
        Product updated = productService.updateProduct(id, request);
        ctx.status(200).json(updated);
    }

    private void deleteProduct(Context ctx) {
        String id = ctx.pathParam("id");
        boolean deactivateOnly = "true".equalsIgnoreCase(ctx.queryParam("deactivate"));
        DeleteResult result = productService.deleteOrDeactivateProduct(id, deactivateOnly);
        ctx.status(200).json(result);
    }

    private ProductRequest parseBody(Context ctx) {
        if (ctx.body().isBlank()) {
            throw new ValidationException("Request body is required.");
        }
        return ctx.bodyAsClass(ProductRequest.class);
    }
}
