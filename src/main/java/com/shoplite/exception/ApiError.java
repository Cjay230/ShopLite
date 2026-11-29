package com.shoplite.exception;

import org.springframework.http.HttpStatus;

/**
 * The single JSON shape for every error the API returns.
 * Example: { "status": 409, "error": "Conflict", "message": "...", "path": "/api/..." }
 * A record: immutable, with equals/hashCode/toString generated.
 */
public record ApiError(int status, String error, String message, String path) {

    public static ApiError of(HttpStatus status, String message, String path) {
        return new ApiError(status.value(), status.getReasonPhrase(), message, path);
    }
}
