package com.shoplite.exception;

import org.springframework.http.HttpStatus;

/** A requested resource (product, category, customer, order...) does not exist. Maps to 404. */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    @Override
    public HttpStatus getStatus() {
        return HttpStatus.NOT_FOUND;
    }
}
