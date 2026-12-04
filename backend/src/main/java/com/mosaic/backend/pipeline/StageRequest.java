package com.mosaic.backend.pipeline;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StageRequest(
        @NotBlank @Size(max = 80) String name
) {}