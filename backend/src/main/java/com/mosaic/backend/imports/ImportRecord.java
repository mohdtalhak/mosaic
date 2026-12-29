package com.mosaic.backend.imports;

import java.util.Map;

/** One cleaned row. Used in the preview answer and sent back unchanged to /commit. */
public record ImportRecord(
        Integer row,                    // row number in the sheet (header is row 1)
        String fullName,
        String email,
        String phone,
        String source,
        String stage,                   // leads only
        Map<String, Object> customData  // keys = custom field keys of this workspace
) {}
