package com.mosaic.backend.pipeline;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** The stage ids in the new order, first = leftmost. Must contain every stage of the workspace exactly once. */
public record ReorderRequest(@NotEmpty List<Long> stageIds) {
}