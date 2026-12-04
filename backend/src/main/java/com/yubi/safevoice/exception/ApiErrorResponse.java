package com.yubi.safevoice.exception;

import java.time.Instant;
import java.util.Map;

/**
 * Standardized error payload returned by all REST endpoints on failure.
 */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> validationErrors
) {
}
