package com.mosaic.backend.workspace;

import com.mosaic.backend.company.Company;
import com.mosaic.backend.customfield.CustomFieldService;
import com.mosaic.backend.pipeline.PipelineStageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class WorkspaceController {

    private final WorkspaceService workspaceService;
    private final PipelineStageService stageService;
    private final CustomFieldService fieldService;

    @GetMapping("/api/workspace/config")
    public WorkspaceConfigResponse config() {
        return build(workspaceService.currentCompany());
    }

    @PutMapping("/api/workspace/settings")
    public WorkspaceConfigResponse settings(@Valid @RequestBody SettingsRequest req) {
        return build(workspaceService.updateSettings(req));
    }

    private WorkspaceConfigResponse build(Company c) {
        return new WorkspaceConfigResponse(c.getId(), c.getName(), c.getBusinessType(),
                c.getBlueprintCode(), c.getModules(), workspaceService.labelsOf(c),
                stageService.list(), fieldService.list(null));
    }
}