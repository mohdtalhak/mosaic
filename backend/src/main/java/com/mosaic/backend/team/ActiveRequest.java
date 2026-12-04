package com.mosaic.backend.team;

import jakarta.validation.constraints.NotNull;

public record ActiveRequest(@NotNull Boolean active) {}