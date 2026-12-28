package com.mosaic.backend.request;

import jakarta.validation.constraints.*;

public record TemplateRequestDto(
        @Pattern(regexp = "NEW_TEMPLATE|CHANGE") String kind,
        @Size(max = 50) String templateCode,
        @NotBlank @Size(max = 100) String businessType,
        @NotBlank @Size(max = 2000) String details,
        @NotBlank @Email @Size(max = 150) String contactEmail,
        @Size(max = 100) String contactName
) {}