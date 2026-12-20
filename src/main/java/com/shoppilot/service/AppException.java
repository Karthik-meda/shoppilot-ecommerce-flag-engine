package com.shoppilot.service;

/**
 * Base domain exception carrying an HTTP status code for centralized error responses.
 */
public class AppException extends RuntimeException {

    private final int statusCode;

    public AppException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
