package com.mosaic.backend.pipeline;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.mosaic.backend.lead.LeadRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PipelineStageService {

    private static final List<String> DEFAULT_STAGES =
            List.of("New", "Contacted", "In progress", "Won", "Lost");

    private final PipelineStageRepository repository;
    private final LeadRepository leadRepository;

    public List<StageResponse> list() {
        return repository.findByCompanyIdOrderBySortOrderAsc(TenantContext.get())
                .stream().map(StageResponse::from).toList();
    }

    @Transactional
    public StageResponse create(StageRequest req) {
        Long companyId = TenantContext.get();
        checkNameFree(companyId, req.name());

        PipelineStage s = new PipelineStage();
        s.setCompanyId(companyId);
        s.setName(req.name().trim());
        s.setSortOrder(repository.findTopByCompanyIdOrderBySortOrderDesc(companyId)
                .map(last -> last.getSortOrder() + 1).orElse(1));
        return StageResponse.from(repository.save(s));
    }

    @Transactional
    public StageResponse rename(Long id, StageRequest req) {
        PipelineStage s = find(id);
        if (!s.getName().equalsIgnoreCase(req.name().trim())) {
            checkNameFree(s.getCompanyId(), req.name());
        }
        s.setName(req.name().trim());
        return StageResponse.from(repository.save(s));
    }

    @Transactional
    public void delete(Long id) {
        PipelineStage s = find(id);
        if (leadRepository.existsByCompanyIdAndStageId(s.getCompanyId(), s.getId())) {
            throw new IllegalArgumentException("Move or delete the leads in this stage first");
        }
        repository.delete(s);
    }

    // Called when a company registers: it has no login yet, so the company id is passed in
    @Transactional
    public void createDefaults(Long companyId) {
        int order = 1;
        for (String name : DEFAULT_STAGES) {
            PipelineStage s = new PipelineStage();
            s.setCompanyId(companyId);
            s.setName(name);
            s.setSortOrder(order++);
            repository.save(s);
        }
    }

    private PipelineStage find(Long id) {
        return repository.findByIdAndCompanyId(id, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Stage not found"));
    }

    private void checkNameFree(Long companyId, String name) {
        if (repository.existsByCompanyIdAndNameIgnoreCase(companyId, name.trim())) {
            throw new IllegalArgumentException("A stage with this name already exists");
        }
    }
}