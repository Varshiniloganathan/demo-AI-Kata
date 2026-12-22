package com.insurance.compliance.dto;

import java.time.Instant;

/**
 * Standard error payload returned for HTTP 4xx/5xx responses.
 */
public record ApiErrorResponse(
        int status,
        String error,
        String message,
        Instant timestamp
) {
}
