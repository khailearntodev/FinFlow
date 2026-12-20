package com.finflow.core.exception;

public class WealthUnauthorizedException extends RuntimeException {
    public WealthUnauthorizedException(String message) {
        super(message);
    }
}
