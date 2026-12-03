package com.mosaic.backend.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.util.Map;

public record CustomerRequest(
        @NotBlank String fullName,
        @Email String email,
        String phone,
        String source,
        Map<String, Object> customData
) {}