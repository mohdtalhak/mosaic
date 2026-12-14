package com.mosaic.backend.activity;

import com.mosaic.backend.common.CurrentUser;
import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.customer.CustomerRepository;
import com.mosaic.backend.lead.Lead;
import com.mosaic.backend.lead.LeadRepository;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ActivityService {

    private final ActivityRepository repository;
    private final LeadRepository leadRepository;
    private final CustomerRepository customerRepository;
    private final AppUserRepository userRepository;

    // ---- what the API uses ----

    public List<ActivityResponse> listForLead(Long leadId) {
        Long companyId = TenantContext.get();
        requireLead(companyId, leadId);
        return toResponses(companyId,
                repository.findByCompanyIdAndLeadIdOrderByCreatedAtDescIdDesc(companyId, leadId));
    }

    public List<ActivityResponse> listForCustomer(Long customerId) {
        Long companyId = TenantContext.get();
        requireCustomer(companyId, customerId);
        return toResponses(companyId,
                repository.findByCompanyIdAndCustomerIdOrderByCreatedAtDescIdDesc(companyId, customerId));
    }

    @Transactional
    public ActivityResponse addToLead(Long leadId, ActivityRequest req) {
        Long companyId = TenantContext.get();
        requireLead(companyId, leadId);
        Activity a = manual(companyId, req);
        a.setLeadId(leadId);
        return toResponses(companyId, List.of(repository.save(a))).get(0);
    }

    @Transactional
    public ActivityResponse addToCustomer(Long customerId, ActivityRequest req) {
        Long companyId = TenantContext.get();
        requireCustomer(companyId, customerId);
        Activity a = manual(companyId, req);
        a.setCustomerId(customerId);
        return toResponses(companyId, List.of(repository.save(a))).get(0);
    }

    @Transactional
    public void delete(Long id, Long currentUserId, boolean moderator) {
        Activity a = repository.findByIdAndCompanyId(id, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Activity not found"));
        if (!a.getType().isManual()) {
            throw new IllegalArgumentException("System entries cannot be deleted");
        }
        if (!moderator && !currentUserId.equals(a.getCreatedBy())) {
            throw new ResourceNotFoundException("Activity not found");
        }
        repository.delete(a);
    }

    // ---- what other services call to write automatic entries ----

    @Transactional
    public void logForLead(Lead lead, ActivityType type, String content) {
        save(lead.getCompanyId(), lead.getId(), null, type, content, CurrentUser.id());
    }

    @Transactional
    public void logForCustomer(Long companyId, Long customerId, ActivityType type, String content) {
        save(companyId, null, customerId, type, content, CurrentUser.id());
    }

    @Transactional
    public void logAutomation(Lead lead, String content) {
        save(lead.getCompanyId(), lead.getId(), null, ActivityType.TASK_CREATED, content, null);
    }

    // ---- helpers ----

    private void save(Long companyId, Long leadId, Long customerId, ActivityType type,
                      String content, Long userId) {
        Activity a = new Activity();
        a.setCompanyId(companyId);
        a.setLeadId(leadId);
        a.setCustomerId(customerId);
        a.setType(type);
        a.setContent(content);
        a.setCreatedBy(userId);
        repository.save(a);
    }

    private Activity manual(Long companyId, ActivityRequest req) {
        if (!req.type().isManual()) {
            throw new IllegalArgumentException("type must be NOTE, CALL or MEETING");
        }
        Activity a = new Activity();
        a.setCompanyId(companyId);              // from the token, never from the request
        a.setType(req.type());
        a.setContent(req.content().trim());
        a.setCreatedBy(CurrentUser.id());
        return a;
    }

    private void requireLead(Long companyId, Long leadId) {
        leadRepository.findByIdAndCompanyId(leadId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found"));
    }

    private void requireCustomer(Long companyId, Long customerId) {
        if (!customerRepository.existsByIdAndCompanyId(customerId, companyId)) {
            throw new ResourceNotFoundException("Customer not found");
        }
    }

    private List<ActivityResponse> toResponses(Long companyId, List<Activity> list) {
        Map<Long, String> names = userRepository.findByCompanyIdOrderByCreatedAtAsc(companyId).stream()
                .collect(Collectors.toMap(AppUser::getId, AppUser::getFullName));
        return list.stream()
                .map(a -> ActivityResponse.from(a, names.getOrDefault(a.getCreatedBy(), "System")))
                .toList();
    }
}