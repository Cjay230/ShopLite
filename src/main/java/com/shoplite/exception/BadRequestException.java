package com.shoplite.exception;

import org.springframework.http.HttpStatus;

/** Input that passes bean validation but is still invalid (e.g. minPrice > maxPrice). Maps to 400. */
public class BadRequestException extends ApiException {

    public BadRequestException(String message) {
        super(message);
    }

    @Override
    public HttpStatus getStatus() {
        return HttpStatus.BAD_REQUEST;
    }
}
