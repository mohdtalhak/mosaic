package com.mosaic.backend.workspace;

import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;

public record SettingsRequest(@NotNull List<String> modules, Map<String, String> labels) {}