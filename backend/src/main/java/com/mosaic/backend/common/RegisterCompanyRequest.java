package com.mosaic.backend.common;

import jakarta.validation.constraints.*;
import com.mosaic.backend.blueprint.Personalization;

public record RegisterCompanyRequest(
        @NotBlank String companyName,
        String businessType,
        @NotBlank String ownerName,
        @Email @NotBlank String email,
        @NotBlank @Size(min = 8) String password,
        String blueprintCode,
        Boolean sampleData,
        Personalization personalization
) {}