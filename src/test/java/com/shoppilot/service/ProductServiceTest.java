package com.shoppilot.service;

import com.shoppilot.config.AppConfig;
import com.shoppilot.model.Product;
import com.shoppilot.repository.JsonProductRepository;
import com.shoppilot.service.ProductService.DeleteResult;
import com.shoppilot.service.ProductService.ProductRequest;
import com.shoppilot.util.JsonFileStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductServiceTest {

    @TempDir
    Path tempDir;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        JsonFileStore store = new JsonFileStore(AppConfig.createObjectMapper());
        JsonProductRepository repository = new JsonProductRepository(tempDir, store);
        productService = new ProductService(repository);
    }

    @Test
    void createProduct_savesValidProductAndDefaultsAvailableToTrue() {
        Product created = productService.createProduct(new ProductRequest(
                "Mechanical Keyboard",
                "Compact tactile keyboard",
                "Electronics",
                new BigDecimal("2499.50"),
                "https://example.com/kb.png",
                null
        ));

        assertNotNull(created.getId());
        assertEquals("Mechanical Keyboard", created.getName());
        assertEquals(new BigDecimal("2499.50"), created.getPrice());
        assertTrue(created.isAvailable());
    }

    @Test
    void createProduct_rejectsBlankNameCategoryAndNegativePrice() {
        assertThrows(ValidationException.class, () -> productService.createProduct(
                new ProductRequest("   ", "desc", "Electronics", BigDecimal.TEN, null, true)
        ));
        assertThrows(ValidationException.class, () -> productService.createProduct(
                new ProductRequest("Mouse", "desc", "", BigDecimal.TEN, null, true)
        ));
        assertThrows(ValidationException.class, () -> productService.createProduct(
                new ProductRequest("Mouse", "desc", "Electronics", new BigDecimal("-1"), null, true)
        ));
    }

    @Test
    void listAvailableProducts_filtersOutUnavailableItems() {
        productService.createProduct(new ProductRequest(
                "Available Item", "Ready to ship", "Books", new BigDecimal("299"), null, true
        ));
        productService.createProduct(new ProductRequest(
                "Hidden Item", "Out of stock", "Books", new BigDecimal("499"), null, false
        ));

        List<Product> available = productService.listAvailableProducts();
        List<Product> all = productService.listAllProducts();

        assertEquals(1, available.size());
        assertEquals("Available Item", available.get(0).getName());
        assertEquals(2, all.size());
    }

    @Test
    void updateProduct_modifiesFields() {
        Product created = productService.createProduct(new ProductRequest(
                "Desk Lamp", "LED lamp", "Home", new BigDecimal("999"), null, true
        ));

        Product updated = productService.updateProduct(created.getId(), new ProductRequest(
                "Desk Lamp Pro", "Dimmable LED lamp", "Home", new BigDecimal("1299"), null, false
        ));

        assertEquals("Desk Lamp Pro", updated.getName());
        assertEquals(new BigDecimal("1299.00"), updated.getPrice());
        assertFalse(updated.isAvailable());
    }

    @Test
    void deleteOrDeactivateProduct_handlesBothModes() {
        Product first = productService.createProduct(new ProductRequest(
                "Notebook", "Ruled", "Stationery", new BigDecimal("120"), null, true
        ));
        Product second = productService.createProduct(new ProductRequest(
                "Pen Set", "Gel pens", "Stationery", new BigDecimal("80"), null, true
        ));

        DeleteResult deactivated = productService.deleteOrDeactivateProduct(first.getId(), true);
        assertEquals("deactivated", deactivated.action());
        assertFalse(productService.getProductById(first.getId()).isAvailable());

        DeleteResult deleted = productService.deleteOrDeactivateProduct(second.getId(), false);
        assertEquals("deleted", deleted.action());
        assertThrows(ResourceNotFoundException.class, () -> productService.getProductById(second.getId()));
    }

    @Test
    void searchAvailableProducts_matchesCaseInsensitiveAndFiltersAndSorts() {
        productService.createProduct(new ProductRequest(
                "Wireless Mouse", "Ergonomic 2.4GHz mouse", "Electronics", new BigDecimal("799"), null, true
        ));
        productService.createProduct(new ProductRequest(
                "Mechanical Keyboard", "Tactile wireless switches", "Electronics", new BigDecimal("2499"), null, true
        ));
        productService.createProduct(new ProductRequest(
                "Hidden Wireless Charger", "Should not appear", "Electronics", new BigDecimal("999"), null, false
        ));
        productService.createProduct(new ProductRequest(
                "Canvas Backpack", "Everyday travel bag", "Bags", new BigDecimal("1499"), null, true
        ));

        List<Product> wireless = productService.searchAvailableProducts("WIRELESS", null, null, null, "price_desc");
        assertEquals(2, wireless.size());
        assertEquals("Mechanical Keyboard", wireless.get(0).getName());
        assertEquals("Wireless Mouse", wireless.get(1).getName());

        List<Product> priceFiltered = productService.searchAvailableProducts(
                null, "electronics", new BigDecimal("500"), new BigDecimal("1000"), "price_asc"
        );
        assertEquals(1, priceFiltered.size());
        assertEquals("Wireless Mouse", priceFiltered.get(0).getName());
    }
}
