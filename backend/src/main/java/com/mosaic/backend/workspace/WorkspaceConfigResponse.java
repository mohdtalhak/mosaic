package com.mosaic.backend.workspace;

import com.mosaic.backend.customfield.FieldResponse;
import com.mosaic.backend.pipeline.StageResponse;

import java.util.List;
import java.util.Map;

public record WorkspaceConfigResponse(Long companyId, String companyName, String businessType,
                                      String blueprintCode, List<String> modules,
                                      Map<String, String> labels, List<StageResponse> stages,
                                      List<FieldResponse> customFields) {}