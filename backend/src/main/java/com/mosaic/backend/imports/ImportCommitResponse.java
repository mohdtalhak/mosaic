package com.mosaic.backend.imports;

import java.util.List;

public record ImportCommitResponse(int imported, int skippedDuplicates, int failed, List<ImportRowResult> problems) {}
