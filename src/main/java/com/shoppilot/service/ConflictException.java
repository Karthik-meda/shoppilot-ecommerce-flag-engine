package com.shoppilot.service;

/**
 * Thrown when attempting to create a resource with a duplicate unique identifier (HTTP 409).
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
