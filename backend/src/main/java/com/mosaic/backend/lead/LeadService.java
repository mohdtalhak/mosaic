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
import com.mosaic.backend.customer.Customer;
import com.mosaic.backend.customer.CustomerResponse;
import com.mosaic.backend.customfield.CustomFieldDefinition;
import com.mosaic.backend.customfield.CustomFieldRepository;
import java.util.function.Function;
import com.mosaic.backend.common.PageResult;
import com.mosaic.backend.common.PageUtil;
import com.mosaic.backend.common.SearchUtil;
import java.util.Comparator;
import com.mosaic.backend.workflow.WorkflowEngine;
import com.mosaic.backend.activity.ActivityService;
import com.mosaic.backend.activity.ActivityType;
import com.mosaic.backend.notification.NotificationService;   // NEW

@Service
@RequiredArgsConstructor
public class LeadService {

    private final LeadRepository leadRepository;
    private final PipelineStageRepository stageRepository;
    private final AppUserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final CustomFieldValidator customFieldValidator;
    private final PaymentRepository paymentRepository;
    private final CustomFieldRepository customFieldRepository;
    private final WorkflowEngine workflowEngine;
    private final ActivityService activityService;
    private final NotificationService notifications;            // NEW

    public PageResult<LeadResponse> list(Long stageId, String q, String sort, String dir,
                                         Integer page, Integer size) {
        PageUtil.checkSort(sort, dir);
        Long companyId = TenantContext.get();
        String needle = SearchUtil.normalize(q);
        List<Lead> leads = (stageId == null)
                ? leadRepository.findByCompanyIdOrderByCreatedAtDesc(companyId)
                : leadRepository.findByCompanyIdAndStageIdOrderByCreatedAtDesc(companyId, stageId);

        Map<Long, String> stageNames = stageRepository
                .findByCompanyIdOrderBySortOrderAsc(companyId).stream()
                .collect(Collectors.toMap(PipelineStage::getId, PipelineStage::getName));

        List<LeadResponse> all = leads.stream()
                .filter(l -> needle == null || SearchUtil.matches(needle, l.getFullName(), l.getEmail(), l.getPhone()))
                .map(l -> LeadResponse.from(l, stageNames.get(l.getStageId())))
                .toList();
        return PageUtil.paginate(sorted(all, sort, dir), page, size);
    }

    private List<LeadResponse> sorted(List<LeadResponse> list, String sort, String dir) {
        boolean byName = "name".equalsIgnoreCase(sort);
        Comparator<LeadResponse> cmp = byName
                ? Comparator.comparing(LeadResponse::fullName, String.CASE_INSENSITIVE_ORDER)
                : Comparator.comparing(LeadResponse::createdAt);
        boolean asc = dir != null ? "asc".equalsIgnoreCase(dir) : byName;
        return list.stream().sorted(asc ? cmp : cmp.reversed()).toList();
    }

    public LeadResponse get(Long id) {
        return toResponse(find(id));
    }

    private String stageName(Long companyId, Long stageId) {
        return stageRepository.findByIdAndCompanyId(stageId, companyId)
                .map(PipelineStage::getName).orElse("?");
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
        Lead saved = leadRepository.save(l);
        activityService.logForLead(saved, ActivityType.CREATED, "Lead created");
        workflowEngine.leadCreated(saved);
        notifyAssigned(saved, null);            // NEW
        return toResponse(saved);
    }

    @Transactional
    public LeadResponse update(Long id, LeadRequest req) {
        Lead l = find(id);
        checkReferences(l.getCompanyId(), req);
        Long assignedBefore = l.getAssignedUserId();   // NEW
        apply(l, req);                          // the stage is changed only through move()
        Lead saved = leadRepository.save(l);
        notifyAssigned(saved, assignedBefore);  // NEW
        return toResponse(saved);
    }

    @Transactional
    public LeadResponse move(Long id, MoveLeadRequest req) {
        Lead l = find(id);
        Long oldStageId = l.getStageId();
        l.setStageId(checkedStage(l.getCompanyId(), req.stageId()).getId());
        l.setUpdatedAt(Instant.now());
        Lead saved = leadRepository.save(l);
        if (!oldStageId.equals(saved.getStageId())) {
            activityService.logForLead(saved, ActivityType.STAGE_CHANGED,
                    "Moved from " + stageName(saved.getCompanyId(), oldStageId)
                            + " to " + stageName(saved.getCompanyId(), saved.getStageId()));
            workflowEngine.leadMovedTo(saved, saved.getStageId());
        }
        return toResponse(saved);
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

    // NEW: tell the person a lead was handed to, unless they did it themselves or already had it
    private void notifyAssigned(Lead l, Long previousAssignee) {
        Long to = l.getAssignedUserId();
        if (to == null || to.equals(previousAssignee) || to.equals(NotificationService.currentUserId())) {
            return;
        }
        notifications.toUser(l.getCompanyId(), to, "LEAD_ASSIGNED", "New lead: " + l.getFullName(),
                l.getSource() == null ? null : "Source: " + l.getSource(), "LEAD", l.getId(), null);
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

    @Transactional
    public ConvertLeadResponse convert(Long id, ConvertLeadRequest req) {
        Lead l = find(id);
        if (l.getCustomerId() != null) {
            throw new IllegalArgumentException("Lead is already linked to a customer");
        }
        Long companyId = l.getCompanyId();
        Long previousStageId = l.getStageId();

        // carry over only the custom fields that exist for both leads and customers, with the same type
        Map<String, CustomFieldDefinition> leadDefs = definitions(companyId, EntityType.LEAD);
        Map<String, CustomFieldDefinition> customerDefs = definitions(companyId, EntityType.CUSTOMER);
        Map<String, Object> carried = new HashMap<>();
        l.getCustomData().forEach((key, value) -> {
            CustomFieldDefinition from = leadDefs.get(key);
            CustomFieldDefinition to = customerDefs.get(key);
            if (from != null && to != null && from.getType() == to.getType()) {
                carried.put(key, value);
            }
        });

        Customer c = new Customer();
        c.setCompanyId(companyId);
        c.setFullName(l.getFullName());
        c.setEmail(l.getEmail());
        c.setPhone(l.getPhone());
        c.setSource(l.getSource());
        c.setCustomData(carried);
        c = customerRepository.save(c);

        l.setCustomerId(c.getId());
        if (req != null && req.stageId() != null) {
            l.setStageId(checkedStage(companyId, req.stageId()).getId());
        }
        l.setUpdatedAt(Instant.now());
        leadRepository.save(l);
        activityService.logForLead(l, ActivityType.CONVERTED, "Converted to customer " + c.getFullName());
        activityService.logForCustomer(companyId, c.getId(), ActivityType.CREATED,
                "Created from lead " + l.getFullName());
        if (!previousStageId.equals(l.getStageId())) {
            activityService.logForLead(l, ActivityType.STAGE_CHANGED,
                    "Moved from " + stageName(companyId, previousStageId)
                            + " to " + stageName(companyId, l.getStageId()));
        }
        if (!previousStageId.equals(l.getStageId())) {
            workflowEngine.leadMovedTo(l, l.getStageId());
        }
        return new ConvertLeadResponse(CustomerResponse.from(c), toResponse(l));
    }

    private Map<String, CustomFieldDefinition> definitions(Long companyId, EntityType type) {
        return customFieldRepository.findByCompanyIdAndEntityTypeOrderByIdAsc(companyId, type).stream()
                .collect(Collectors.toMap(CustomFieldDefinition::getFieldKey, Function.identity()));
    }

}