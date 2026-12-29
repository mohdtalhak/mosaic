package com.mosaic.backend.imports;

import java.util.List;

public record ImportPreviewResponse(
        String entity,
        int total,
        int ok,
        int warnings,
        int duplicates,
        int errors,
        List<ImportRowResult> rows,
        List<String> notes,                    // things the AI could not place in a field (untrusted text, show as plain text)
        List<ImportFieldInfo> requiredFields   // required custom fields of this workspace
) {}
