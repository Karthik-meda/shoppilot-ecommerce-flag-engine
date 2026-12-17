package com.shoppilot.service;

/**
 * Thrown when client input violates business or field validation rules (HTTP 400).
 */
public class ValidationException extends RuntimeException {

    public ValidationException(String message) {
        super(message);
    }
}
