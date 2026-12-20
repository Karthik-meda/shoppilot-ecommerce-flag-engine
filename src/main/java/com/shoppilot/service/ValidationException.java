package com.shoppilot.service;

public class ValidationException extends AppException {
    public ValidationException(String message) {
        super(400, message);
    }
}
