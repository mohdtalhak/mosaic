package com.mosaic.backend.workflow;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.pipeline.PipelineStage;
import com.mosaic.backend.pipeline.PipelineStageRepository;
import com.mosaic.backend.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WorkflowService {

    private final WorkflowRuleRepository repository;
    private final PipelineStageRepository stageRepository;
    private final AppUserRepository userRepository;

    public List<WorkflowResponse> list() {
        Long companyId = TenantContext.get();
        Map<Long, String> stageNames = stageRepository.findByCompanyIdOrderBySortOrderAsc(companyId).stream()
                .collect(Collectors.toMap(PipelineStage::getId, PipelineStage::getName));
        return repository.findByCompanyIdOrderByIdAsc(companyId).stream()
                .map(r -> WorkflowResponse.from(r, stageNames.get(r.getTriggerStageId())))
                .toList();
    }

    @Transactional
    public WorkflowResponse create(WorkflowRequest req) {
        Long companyId = TenantContext.get();
        WorkflowRule r = new WorkflowRule();
        r.setCompanyId(companyId);              // from the token, never from the request
        apply(r, req, companyId);
        return toResponse(repository.save(r));
    }

    @Transactional
    public WorkflowResponse update(Long id, WorkflowRequest req) {
        WorkflowRule r = find(id);
        apply(r, req, r.getCompanyId());
        return toResponse(repository.save(r));
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(find(id));
    }

    private WorkflowRule find(Long id) {
        return repository.findByIdAndCompanyId(id, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Rule not found"));
    }

    private WorkflowResponse toResponse(WorkflowRule r) {
        String stageName = r.getTriggerStageId() == null ? null
                : stageRepository.findByIdAndCompanyId(r.getTriggerStageId(), r.getCompanyId())
                        .map(PipelineStage::getName).orElse(null);
        return WorkflowResponse.from(r, stageName);
    }

    // Every id that comes from the request must belong to the caller's own company
    private void apply(WorkflowRule r, WorkflowRequest req, Long companyId) {
        if (req.trigger() == WorkflowTrigger.LEAD_STAGE_CHANGED) {
            if (req.triggerStageId() == null
                    || stageRepository.findByIdAndCompanyId(req.triggerStageId(), companyId).isEmpty()) {
                throw new IllegalArgumentException("Invalid triggerStageId");
            }
            r.setTriggerStageId(req.triggerStageId());
        } else {
            r.setTriggerStageId(null);
        }
        if (req.assignTo() == AssignTarget.SPECIFIC_USER) {
            if (req.assignUserId() == null
                    || !userRepository.existsByIdAndCompanyId(req.assignUserId(), companyId)) {
                throw new IllegalArgumentException("Invalid assignUserId");
            }
            r.setAssignUserId(req.assignUserId());
        } else {
            r.setAssignUserId(null);
        }
        r.setName(req.name().trim());
        r.setTriggerType(req.trigger());
        r.setActionType(WorkflowAction.CREATE_TASK);
        r.setTaskTitle(req.taskTitle().trim());
        r.setTaskDescription(req.taskDescription());
        r.setDueInDays(req.dueInDays());
        r.setAssignTo(req.assignTo());
        r.setActive(req.active() == null || req.active());
    }
}