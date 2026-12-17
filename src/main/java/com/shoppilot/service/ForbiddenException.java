package com.shoppilot.service;

/**
 * Thrown when an authenticated user lacks permission for a resource (HTTP 403).
 */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
