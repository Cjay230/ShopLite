package com.shoplite.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Body of POST /api/customers. The service also lowercases the email. */
public record CustomerRequest(
        @NotBlank String fullName,
        @NotBlank @Email String email) {

    /** Trims before validation runs, so " ana@test.com " is accepted as "ana@test.com". */
    public CustomerRequest {
        fullName = fullName == null ? null : fullName.trim();
        email = email == null ? null : email.trim();
    }
}
