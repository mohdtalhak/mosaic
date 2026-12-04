package com.mosaic.backend.customfield;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateFieldRequest(
        @NotBlank @Size(max = 100) String label,
        boolean required,
        List<String> options
) {}