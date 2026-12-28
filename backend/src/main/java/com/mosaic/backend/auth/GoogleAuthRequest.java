package com.mosaic.backend.auth;

import com.mosaic.backend.blueprint.Personalization;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// idToken is always needed. The rest is only used when the Google account has no Mosaic account yet.
public record GoogleAuthRequest(
        @NotBlank @Size(max = 4096) String idToken,
        @Size(max = 100) String companyName,
        @Size(max = 100) String businessType,
        @Size(max = 50) String blueprintCode,
        Boolean sampleData,
        Personalization personalization
) {}