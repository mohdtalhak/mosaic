package com.mosaic.backend.activity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ActivityRequest(
        @NotNull ActivityType type,
        @NotBlank @Size(max = 2000) String content
) {}