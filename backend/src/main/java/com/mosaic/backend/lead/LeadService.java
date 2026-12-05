package com.mosaic.backend.lead;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.customer.CustomerRepository;
import com.mosaic.backend.pipeline.PipelineStage;
import com.mosaic.backend.pipeline.PipelineStageRepository;
import com.mosaic.backend.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.mosaic.backend.customfield.CustomFieldValidator;
import com.mosaic.backend.customfield.EntityType;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.mosaic.backend.payment.PaymentRepository;

@Service
@RequiredArgsConstructor
public class LeadService {

    private final LeadRepository leadRepository;
    private final PipelineStageRepository stageRepository;
    private final AppUserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final CustomFieldValidator customFieldValidator;
    private final PaymentRepository paymentRepository;

    public List<LeadResponse> list(Long stageId) {
        Long companyId = TenantContext.get();
        List<Lead> leads = (stageId == null)
                ? leadRepository.findByCompanyIdOrderByCreatedAtDesc(companyId)
                : leadRepository.findByCompanyIdAndStageIdOrderByCreatedAtDesc(companyId, stageId);

        Map<Long, String> stageNames = stageRepository
                .findByCompanyIdOrderBySortOrderAsc(companyId).stream()
                .collect(Collectors.toMap(PipelineStage::getId, PipelineStage::getName));

        return leads.stream()
                .map(l -> LeadResponse.from(l, stageNames.get(l.getStageId())))
                .toList();
    }

    public LeadResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public LeadResponse create(LeadRequest req) {
        Long companyId = TenantContext.get();
        checkReferences(companyId, req);

        Lead l = new Lead();
        l.setCompanyId(companyId);              // from the token, never from the request
        l.setStageId(req.stageId() != null ? checkedStage(companyId, req.stageId()).getId()
                                           : firstStage(companyId).getId());
        apply(l, req);
        return toResponse(leadRepository.save(l));
    }

    @Transactional
    public LeadResponse update(Long id, LeadRequest req) {
        Lead l = find(id);
        checkReferences(l.getCompanyId(), req);
        apply(l, req);                          // the stage is changed only through move()
        return toResponse(leadRepository.save(l));
    }

    @Transactional
    public LeadResponse move(Long id, MoveLeadRequest req) {
        Lead l = find(id);
        l.setStageId(checkedStage(l.getCompanyId(), req.stageId()).getId());
        l.setUpdatedAt(Instant.now());
        return toResponse(leadRepository.save(l));
    }

    @Transactional
    public void delete(Long id) {
        Lead l = find(id);
        if (paymentRepository.existsByCompanyIdAndLeadId(l.getCompanyId(), l.getId())) {
            throw new IllegalArgumentException("This lead has payments and cannot be deleted");
        }
        leadRepository.delete(l);
    }

    private Lead find(Long id) {
        return leadRepository.findByIdAndCompanyId(id, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found"));
    }

    private LeadResponse toResponse(Lead l) {
        String stageName = stageRepository.findByIdAndCompanyId(l.getStageId(), l.getCompanyId())
                .map(PipelineStage::getName).orElse(null);
        return LeadResponse.from(l, stageName);
    }

    private PipelineStage checkedStage(Long companyId, Long stageId) {
        return stageRepository.findByIdAndCompanyId(stageId, companyId)
                .orElseThrow(() -> new IllegalArgumentException("Invalid stageId"));
    }

    private PipelineStage firstStage(Long companyId) {
        return stageRepository.findByCompanyIdOrderBySortOrderAsc(companyId).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Create a pipeline stage first"));
    }

    // Every id that comes from the request must belong to the caller's own company
    private void checkReferences(Long companyId, LeadRequest req) {
        if (req.assignedUserId() != null
                && !userRepository.existsByIdAndCompanyId(req.assignedUserId(), companyId)) {
            throw new IllegalArgumentException("Invalid assignedUserId");
        }
        if (req.customerId() != null
                && !customerRepository.existsByIdAndCompanyId(req.customerId(), companyId)) {
            throw new IllegalArgumentException("Invalid customerId");
        }
    }

    private void apply(Lead l, LeadRequest req) {
        customFieldValidator.validate(EntityType.LEAD, req.customData());
        l.setFullName(req.fullName());
        l.setEmail(req.email());
        l.setPhone(req.phone());
        l.setSource(req.source());
        l.setAssignedUserId(req.assignedUserId());
        l.setCustomerId(req.customerId());
        l.setCustomData(req.customData() != null ? req.customData() : new HashMap<>());
        l.setUpdatedAt(Instant.now());
    }
}