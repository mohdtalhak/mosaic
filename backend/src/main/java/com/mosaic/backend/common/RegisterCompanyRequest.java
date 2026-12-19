package com.mosaic.backend.common;

import jakarta.validation.constraints.*;

public record RegisterCompanyRequest(
        @NotBlank String companyName,
        String businessType,
        @NotBlank String ownerName,
        @Email @NotBlank String email,
        @NotBlank @Size(min = 8) String password,
        String blueprintCode,
        Boolean sampleData
) {}