package com.yubi.safevoice.exception;

/**
 * Thrown when a requested domain entity does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
