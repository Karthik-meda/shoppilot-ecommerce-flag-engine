package com.shoppilot.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Utility for safely reading and atomically writing JSON list files.
 */
public class JsonFileStore {

    private final ObjectMapper objectMapper;

    public JsonFileStore(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Loads a JSON array from disk, creating an empty array file if none exists.
     * Throws an IllegalStateException if existing JSON is malformed so corrupted data is never silently erased.
     */
    public <T> List<T> readList(Path filePath, TypeReference<List<T>> typeReference) {
        try {
            Path parent = filePath.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }

            if (!Files.exists(filePath)) {
                writeList(filePath, List.of());
                return new ArrayList<>();
            }

            if (Files.size(filePath) == 0) {
                throw new IllegalStateException(
                        "JSON data file is empty and cannot be parsed safely: " + filePath.toAbsolutePath()
                );
            }

            List<T> loaded = objectMapper.readValue(filePath.toFile(), typeReference);
            return loaded == null ? new ArrayList<>() : new ArrayList<>(loaded);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Failed to load JSON data from " + filePath.toAbsolutePath() + ": " + e.getMessage(),
                    e
            );
        }
    }

    /**
     * Writes data to a temporary sibling file, flushes it, and atomically replaces the target file.
     */
    public <T> void writeList(Path filePath, List<T> items) {
        Path absolutePath = filePath.toAbsolutePath();
        Path parent = absolutePath.getParent();
        Path tempFile = null;

        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }

            tempFile = Files.createTempFile(parent, absolutePath.getFileName().toString(), ".tmp");
            try (OutputStream out = Files.newOutputStream(tempFile)) {
                objectMapper.writerWithDefaultPrettyPrinter().writeValue(out, items);
                out.flush();
            }

            try {
                Files.move(tempFile, absolutePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(tempFile, absolutePath, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                    // Best-effort cleanup of failed temp file.
                }
            }
            throw new IllegalStateException(
                    "Failed to persist JSON data to " + absolutePath + ": " + e.getMessage(),
                    e
            );
        }
    }
}
