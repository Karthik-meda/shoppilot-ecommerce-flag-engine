package com.shoppilot.repository;

import com.shoppilot.config.AppConfig;
import com.shoppilot.model.Product;
import com.shoppilot.util.JsonFileStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonProductRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void constructor_createsEmptyJsonFileWhenMissing() throws IOException {
        JsonFileStore store = new JsonFileStore(AppConfig.createObjectMapper());
        JsonProductRepository repository = new JsonProductRepository(tempDir, store);

        Path productsFile = tempDir.resolve("products.json");
        assertTrue(Files.exists(productsFile));
        assertEquals("[]", Files.readString(productsFile).replaceAll("\\s+", ""));
        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void saveAndReload_persistsProductsAcrossRestarts() {
        JsonFileStore store = new JsonFileStore(AppConfig.createObjectMapper());
        JsonProductRepository firstRepo = new JsonProductRepository(tempDir, store);

        Product product = new Product(
                "prod-101",
                "Wireless Mouse",
                "Ergonomic optical mouse",
                "Electronics",
                new BigDecimal("799.00"),
                null,
                true,
                "2026-12-17T09:00:00Z",
                "2026-12-17T09:00:00Z"
        );
        firstRepo.save(product);

        // Simulate server restart by creating a new repository reading the same data directory.
        JsonProductRepository reloadedRepo = new JsonProductRepository(tempDir, store);
        List<Product> reloaded = reloadedRepo.findAll();

        assertEquals(1, reloaded.size());
        assertEquals("Wireless Mouse", reloaded.get(0).getName());
        assertEquals(new BigDecimal("799.00"), reloaded.get(0).getPrice());
    }

    @Test
    void deleteById_removesProductFromDisk() {
        JsonFileStore store = new JsonFileStore(AppConfig.createObjectMapper());
        JsonProductRepository repo = new JsonProductRepository(tempDir, store);

        repo.save(new Product(
                "prod-202", "USB-C Hub", "7-in-1 hub", "Accessories",
                new BigDecimal("1499"), null, true, null, null
        ));

        assertTrue(repo.deleteById("prod-202"));
        assertFalse(repo.deleteById("prod-202"));

        JsonProductRepository reloadedRepo = new JsonProductRepository(tempDir, store);
        assertTrue(reloadedRepo.findAll().isEmpty());
    }

    @Test
    void constructor_throwsClearErrorWithoutOverwritingMalformedJson() throws IOException {
        Path productsFile = tempDir.resolve("products.json");
        String malformedContent = "{ not valid json ";
        Files.writeString(productsFile, malformedContent);

        JsonFileStore store = new JsonFileStore(AppConfig.createObjectMapper());
        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> new JsonProductRepository(tempDir, store)
        );

        assertTrue(ex.getMessage().contains("Failed to load JSON data"));
        assertEquals(malformedContent, Files.readString(productsFile));
    }
}
