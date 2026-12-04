package com.yubi.safevoice.exception;

/**
 * Thrown when attempting to create a resource with a conflicting unique key.
 */
public class DuplicateResourceException extends RuntimeException {
    public DuplicateResourceException(String message) {
        super(message);
    }
}
