package com.mosaic.backend.blueprint;

import java.util.List;
import java.util.Map;

// What a visitor may choose BEFORE registering. Null = keep the template default.
public record Personalization(
        List<String> stages,         // stage names to keep
        List<String> fields,         // custom field keys to keep
        List<String> workflows,      // workflow rule names to keep
        List<String> modules,        // modules to keep switched on
        Map<String, String> labels   // renames, e.g. {"customer": "Client"}
) {}