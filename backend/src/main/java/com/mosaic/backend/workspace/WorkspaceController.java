package com.mosaic.backend.workspace;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import com.mosaic.backend.customfield.CustomFieldService;
import com.mosaic.backend.pipeline.PipelineStageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class WorkspaceController {

    private final CompanyRepository companyRepository;
    private final PipelineStageService stageService;
    private final CustomFieldService fieldService;

    @GetMapping("/api/workspace/config")
    public WorkspaceConfigResponse config() {
        Company c = companyRepository.findById(TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        return new WorkspaceConfigResponse(c.getId(), c.getName(), c.getBusinessType(),
                c.getBlueprintCode(), stageService.list(), fieldService.list(null));
    }
}