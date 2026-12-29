package com.mosaic.backend.imports;

import java.util.List;

/** status: OK, WARNING (importable, something was ignored), DUPLICATE (skipped), ERROR (cannot import). */
public record ImportRowResult(int row, String status, List<String> messages, ImportRecord record) {}
