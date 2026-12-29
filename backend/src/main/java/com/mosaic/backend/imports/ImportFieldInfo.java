package com.mosaic.backend.imports;

import java.util.List;

/** A custom field of the workspace (used to ask the user for required values the sheet did not have). */
public record ImportFieldInfo(String key, String label, String type, List<String> options) {}
