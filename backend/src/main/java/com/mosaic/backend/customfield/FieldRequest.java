package com.mosaic.backend.customfield;

import jakarta.validation.constraints.*;

import java.util.List;

public record FieldRequest(
        @NotNull EntityType entityType,
        @NotBlank @Pattern(regexp = "^[a-z][a-z0-9_]{0,48}$",
                message = "must be lowercase letters, digits or underscores, starting with a letter")
        String key,
        @NotBlank @Size(max = 100) String label,
        @NotNull FieldType type,
        boolean required,
        List<String> options
) {}