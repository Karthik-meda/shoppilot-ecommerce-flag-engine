package com.shoppilot.service;

/**
 * Thrown when authentication is missing, invalid, or expired (HTTP 401).
 */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}
