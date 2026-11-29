package com.shoplite.exception;

import org.springframework.http.HttpStatus;

/**
 * Base class for every error the API raises on purpose.
 * Each subclass decides its own HTTP status, so the GlobalExceptionHandler
 * can treat all of them the same way (polymorphism).
 * Unchecked (extends RuntimeException) so a throw inside @Transactional rolls back.
 */
public abstract class ApiException extends RuntimeException {

    protected ApiException(String message) {
        super(message);
    }

    public abstract HttpStatus getStatus();
}
