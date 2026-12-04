package com.mosaic.backend.lead;

import jakarta.validation.constraints.NotNull;

public record MoveLeadRequest(@NotNull Long stageId) {}