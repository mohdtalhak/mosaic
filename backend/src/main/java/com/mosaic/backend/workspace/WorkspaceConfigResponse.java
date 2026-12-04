package com.mosaic.backend.workspace;

import com.mosaic.backend.customfield.FieldResponse;
import com.mosaic.backend.pipeline.StageResponse;

import java.util.List;

public record WorkspaceConfigResponse(Long companyId, String companyName, String businessType,
                                      String blueprintCode, List<StageResponse> stages,
                                      List<FieldResponse> customFields) {}