package com.shoppilot.service;

public class ConflictException extends AppException {
    public ConflictException(String message) {
        super(409, message);
    }
}
