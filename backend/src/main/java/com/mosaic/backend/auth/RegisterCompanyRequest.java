package com.mosaic.backend.auth;

import jakarta.validation.constraints.*;

public record RegisterCompanyRequest(
        @NotBlank String companyName,
        String businessType,
        @NotBlank String ownerName,
        @Email @NotBlank String email,
        @NotBlank @Size(min = 8) String password
) {}