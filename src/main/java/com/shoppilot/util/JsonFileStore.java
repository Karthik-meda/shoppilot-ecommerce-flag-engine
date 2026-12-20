package com.shoppilot.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;

/**
 * Safe JSON file persistence helper using temp-file + atomic replace.
 */
public class JsonFileStore {

    public List<Map<String, Object>> readList(Path filePath) {
        try {
            Path absolutePath = filePath.toAbsolutePath();
            Path parent = absolutePath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }

            if (!Files.exists(absolutePath)) {
                writeList(absolutePath, List.of());
                return List.of();
            }

            String raw = Files.readString(absolutePath, StandardCharsets.UTF_8);
            if (raw.isBlank()) {
                throw new IllegalStateException("JSON data file is empty and cannot be parsed safely: " + absolutePath);
            }

            return JsonUtil.parseObjectList(raw);
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException(
                    "Failed to load JSON data from " + filePath.toAbsolutePath() + ": " + e.getMessage(),
                    e
            );
        }
    }

    public void writeList(Path filePath, List<Map<String, Object>> items) {
        Path absolutePath = filePath.toAbsolutePath();
        Path parent = absolutePath.getParent();
        Path tempFile = null;

        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }

            tempFile = Files.createTempFile(parent, absolutePath.getFileName().toString(), ".tmp");
            Files.writeString(tempFile, JsonUtil.stringify(items), StandardCharsets.UTF_8);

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
                    // Best-effort temp file cleanup.
                }
            }
            throw new IllegalStateException(
                    "Failed to persist JSON data to " + absolutePath + ": " + e.getMessage(),
                    e
            );
        }
    }
}
