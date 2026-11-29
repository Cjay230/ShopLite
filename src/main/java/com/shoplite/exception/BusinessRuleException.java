package com.shoplite.exception;

import org.springframework.http.HttpStatus;

/** The request is well formed but breaks a business rule (stock, workflow, safe delete...). Maps to 409. */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String message) {
        super(message);
    }

    @Override
    public HttpStatus getStatus() {
        return HttpStatus.CONFLICT;
    }
}
