package com.mosaic.backend.job;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.customer.Customer;
import com.mosaic.backend.customer.CustomerRepository;
import com.mosaic.backend.customfield.CustomFieldValidator;
import com.mosaic.backend.customfield.EntityType;
import com.mosaic.backend.inventory.InventoryItem;
import com.mosaic.backend.inventory.InventoryItemRepository;
import com.mosaic.backend.inventory.StockMovement;
import com.mosaic.backend.inventory.StockMovementRepository;
import com.mosaic.backend.job.JobDtos.*;
import com.mosaic.backend.lead.LeadRepository;
import com.mosaic.backend.notification.NotificationService;
import com.mosaic.backend.renewal.RenewalService;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import com.mosaic.backend.workspace.WorkspaceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j                                          // NEW
@Service
@RequiredArgsConstructor
public class JobService {

    private final JobRepository jobRepo;
    private final JobStatusRepository statusRepo;
    private final JobNoteRepository noteRepo;
    private final JobPartRepository partRepo;
    private final CustomerRepository customerRepository;
    private final LeadRepository leadRepository;
    private final AppUserRepository userRepository;
    private final InventoryItemRepository inventory;
    private final StockMovementRepository movements;
    private final WorkspaceService workspaceService;
    private final CustomFieldValidator fieldValidator;
    private final NotificationService notifications;
    private final RenewalService renewals;      // NEW

    // ---------- reading ----------

    public List<StatusResponse> statuses() {
        return statusRepo.findByCompanyIdOrderBySortOrderAsc(TenantContext.get()).stream()
                .map(s -> new StatusResponse(s.getId(), s.getName(), s.getSortOrder(), s.getKind()))
                .toList();
    }

    // Staff always see only the jobs assigned to them, whatever filter they send
    public List<JobResponse> list(Long statusId, Long assignedUserId, Long customerId, boolean mine,
                                  boolean overdue, String q, Long userId, boolean staff) {
        Long companyId = TenantContext.get();
        Map<Long, JobStatus> st = statusMap(companyId);
        Long assignee = (staff || mine) ? userId : assignedUserId;
        String needle = q == null || q.isBlank() ? null : q.trim().toLowerCase();
        LocalDate today = LocalDate.now();

        List<Job> found = jobRepo.findByCompanyIdOrderByCreatedAtDesc(companyId).stream()
                .filter(j -> statusId == null || statusId.equals(j.getStatusId()))
                .filter(j -> assignee == null || assignee.equals(j.getAssignedUserId()))
                .filter(j -> customerId == null || customerId.equals(j.getCustomerId()))
                .filter(j -> !overdue || isOverdue(j, st, today))
                .filter(j -> needle == null || matches(j, needle))
                .toList();
        return respond(found, st, !staff);
    }

    public JobDetail get(Long id, Long userId, boolean staff) {
        return detail(find(id, userId, staff), !staff);
    }

    public JobSummary summary(Long userId, boolean staff) {
        Long companyId = TenantContext.get();
        Map<Long, JobStatus> st = statusMap(companyId);
        LocalDate today = LocalDate.now();
        Instant cutoff = Instant.now().minus(30, ChronoUnit.DAYS);

        int open = 0, overdue = 0, unassigned = 0, done = 0;
        BigDecimal billed = BigDecimal.ZERO;
        Map<Long, Integer> counts = new HashMap<>();
        for (Job j : jobRepo.findByCompanyIdOrderByCreatedAtDesc(companyId)) {
            if (staff && !userId.equals(j.getAssignedUserId())) {
                continue;
            }
            JobStatus s = st.get(j.getStatusId());
            if (s == null) {
                continue;
            }
            counts.merge(s.getId(), 1, Integer::sum);
            if (s.getKind() == JobKind.OPEN) {
                open++;
                if (isOverdue(j, st, today)) overdue++;
                if (j.getAssignedUserId() == null) unassigned++;
            } else if (s.getKind() == JobKind.DONE && j.getCompletedAt() != null
                    && j.getCompletedAt().isAfter(cutoff)) {
                done++;
                if (j.getFinalAmount() != null) billed = billed.add(j.getFinalAmount());
            }
        }
        List<StatusCount> byStatus = st.values().stream()
                .map(s -> new StatusCount(s.getId(), s.getName(), s.getKind(), counts.getOrDefault(s.getId(), 0)))
                .toList();
        return new JobSummary(open, overdue, unassigned, done, staff ? null : billed, byStatus);
    }

    // ---------- writing ----------

    @Transactional
    public JobDetail create(JobRequest req, Long userId) {
        Long companyId = TenantContext.get();
        JobStatus status = req.statusId() == null
                ? statusRepo.findByCompanyIdOrderBySortOrderAsc(companyId).stream().findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("This workspace has no job statuses yet"))
                : statusRepo.findByIdAndCompanyId(req.statusId(), companyId)
                        .orElseThrow(() -> new IllegalArgumentException("Invalid statusId"));
        checkReferences(companyId, req);
        Map<String, Object> data = customData(req);
        fieldValidator.validate(EntityType.JOB, data);

        Job j = new Job();
        j.setCompanyId(companyId);              // from the token, never from the request
        j.setJobNo(jobRepo.maxJobNo(companyId) + 1);
        j.setStatusId(status.getId());
        j.setCompletedAt(status.getKind() == JobKind.DONE ? Instant.now() : null);
        j.setCreatedBy(userId);
        apply(j, req, data);
        j = jobRepo.save(j);
        note(companyId, j.getId(), "STATUS", "Job created", userId);
        notifyAssigned(j, null, userId);
        return detail(j, true);
    }

    @Transactional
    public JobDetail update(Long id, JobRequest req, Long userId) {
        Job j = find(id, userId, false);
        checkReferences(j.getCompanyId(), req);
        Map<String, Object> data = customData(req);
        fieldValidator.validate(EntityType.JOB, data);
        Long before = j.getAssignedUserId();
        apply(j, req, data);
        j = jobRepo.save(j);
        notifyAssigned(j, before, userId);
        return detail(j, true);
    }

    @Transactional
    public JobDetail changeStatus(Long id, Long statusId, Long userId, boolean staff) {
        Job j = find(id, userId, staff);
        Long companyId = j.getCompanyId();
        JobStatus next = statusRepo.findByIdAndCompanyId(statusId, companyId)
                .orElseThrow(() -> new IllegalArgumentException("Invalid statusId"));
        if (!next.getId().equals(j.getStatusId())) {
            String oldName = statusRepo.findByIdAndCompanyId(j.getStatusId(), companyId)
                    .map(JobStatus::getName).orElse("?");
            j.setStatusId(next.getId());
            j.setCompletedAt(next.getKind() == JobKind.DONE ? Instant.now() : null);
            touch(j);
            jobRepo.save(j);
            note(companyId, j.getId(), "STATUS", "Status: " + oldName + " to " + next.getName(), userId);
            // Any status with "ready" in its name (Ready for delivery, Ready for pickup...) tells the team
            if (next.getName().toLowerCase().contains("ready")) {
                notifyReady(j, next, userId);
            }
            // NEW: a finished job can create renewal reminders (next service due...). A problem here never stops the status change.
            if (next.getKind() == JobKind.DONE) {
                try {
                    renewals.onJobDone(j);
                } catch (Exception e) {
                    log.warn("Renewal rules for job {} failed: {}", j.getId(), e.getMessage());
                }
            }
        }
        return detail(j, !staff);
    }

    @Transactional
    public JobDetail assign(Long id, Long targetUserId, Long actorId) {
        Job j = find(id, actorId, false);
        Long companyId = j.getCompanyId();
        String who = "nobody";
        if (targetUserId != null) {
            if (!userRepository.existsByIdAndCompanyId(targetUserId, companyId)) {
                throw new IllegalArgumentException("Invalid userId");
            }
            who = userRepository.findById(targetUserId).map(AppUser::getFullName).orElse("?");
        }
        Long before = j.getAssignedUserId();
        j.setAssignedUserId(targetUserId);
        touch(j);
        jobRepo.save(j);
        note(companyId, j.getId(), "STATUS", "Assigned to " + who, actorId);
        notifyAssigned(j, before, actorId);
        return detail(j, true);
    }

    @Transactional
    public JobDetail addNote(Long id, String content, Long userId, boolean staff) {
        Job j = find(id, userId, staff);
        note(j.getCompanyId(), j.getId(), "NOTE", content.trim(), userId);
        touch(j);
        jobRepo.save(j);
        return detail(j, !staff);
    }

    // Takes the part out of stock (with a history entry) and remembers its name and price on the job
    @Transactional
    public JobDetail addPart(Long id, PartRequest req, Long userId, boolean staff) {
        Long companyId = TenantContext.get();
        if (!workspaceService.isEnabled(companyId, "INVENTORY")) {
            throw new IllegalArgumentException("The stock module is switched off for this workspace");
        }
        Job job = find(id, userId, staff);
        InventoryItem item = inventory.findByIdAndCompanyId(req.itemId(), companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Item not found"));
        Long itemId = item.getId();
        String itemName = item.getName();
        BigDecimal price = item.getUnitPrice();
        int left = item.getQuantity();
        Long jobId = job.getId();
        int jobNo = job.getJobNo();

        int rows = inventory.adjust(itemId, companyId, -req.quantity(), Instant.now());
        if (rows == 0) {
            throw new IllegalArgumentException("Not enough stock. Only " + left + " left");
        }
        movement(companyId, itemId, -req.quantity(), "Used on " + code(jobNo), userId);

        JobPart p = new JobPart();
        p.setCompanyId(companyId);
        p.setJobId(jobId);
        p.setItemId(itemId);
        p.setItemName(itemName);
        p.setQuantity(req.quantity());
        p.setUnitPrice(price);
        p.setCreatedBy(userId);
        partRepo.save(p);

        inventory.findByIdAndCompanyId(itemId, companyId).ifPresent(notifications::lowStock);

        Job fresh = find(id, userId, staff);    // the stock update cleared the session, so load the job again
        touch(fresh);
        jobRepo.save(fresh);
        return detail(fresh, !staff);
    }

    @Transactional
    public JobDetail removePart(Long id, Long partId, Long userId, boolean staff) {
        Long companyId = TenantContext.get();
        Job job = find(id, userId, staff);
        JobPart part = partRepo.findByIdAndJobIdAndCompanyId(partId, job.getId(), companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Part not found"));
        Long jobId = job.getId();
        int jobNo = job.getJobNo();
        Long itemId = part.getItemId();
        int qty = part.getQuantity();
        partRepo.delete(part);
        if (itemId != null && inventory.adjust(itemId, companyId, qty, Instant.now()) > 0) {
            movement(companyId, itemId, qty, "Returned from " + code(jobNo), userId);
        }
        Job fresh = find(id, userId, staff);
        touch(fresh);
        jobRepo.save(fresh);
        return detail(fresh, !staff);
    }

    @Transactional
    public void delete(Long id) {
        jobRepo.delete(find(id, null, false));  // notes and parts go with it; parts are not returned to stock
    }

    // ---------- helpers ----------

    private Job find(Long id, Long userId, boolean staff) {
        Job j = jobRepo.findByIdAndCompanyId(id, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Job not found"));
        // staff cannot even see that other people's jobs exist
        if (staff && !Objects.equals(userId, j.getAssignedUserId())) {
            throw new ResourceNotFoundException("Job not found");
        }
        return j;
    }

    // Tell the new assignee, unless they did it themselves or already had the job
    private void notifyAssigned(Job j, Long previousAssignee, Long actorId) {
        Long to = j.getAssignedUserId();
        if (to == null || to.equals(actorId) || to.equals(previousAssignee)) {
            return;
        }
        notifications.toUser(j.getCompanyId(), to, "JOB_ASSIGNED",
                "Job " + code(j.getJobNo()) + " assigned to you", j.getTitle(), "JOB", j.getId(), null);
    }

    // Whoever opened the job, whoever works on it, and the owners and managers (not the person who did it)
    private void notifyReady(Job j, JobStatus status, Long actorId) {
        String title = "Job " + code(j.getJobNo()) + " is " + status.getName().toLowerCase();
        String key = "job-ready-" + j.getId() + "-" + status.getId() + "-" + LocalDate.now();
        Set<Long> people = new HashSet<>();
        if (j.getCreatedBy() != null) people.add(j.getCreatedBy());
        if (j.getAssignedUserId() != null) people.add(j.getAssignedUserId());
        people.remove(actorId);
        for (Long to : people) {
            notifications.toUser(j.getCompanyId(), to, "JOB_READY", title, j.getTitle(), "JOB", j.getId(), key);
        }
        notifications.toManagers(j.getCompanyId(), actorId, "JOB_READY", title, j.getTitle(), "JOB", j.getId(), key);
    }

    private void apply(Job j, JobRequest req, Map<String, Object> data) {
        j.setTitle(req.title().trim());
        j.setDescription(req.description() == null || req.description().isBlank() ? null : req.description().trim());
        j.setCustomerId(req.customerId());
        j.setLeadId(req.leadId());
        j.setAssignedUserId(req.assignedUserId());
        j.setEstimateAmount(req.estimateAmount());
        j.setFinalAmount(req.finalAmount());
        j.setDueDate(req.dueDate());
        j.setCustomData(data);
        touch(j);
    }

    private void touch(Job j) {
        j.setUpdatedAt(Instant.now());
        j.setSample(false);                     // a changed demo job now belongs to the owner
    }

    private Map<String, Object> customData(JobRequest req) {
        return req.customData() == null ? new HashMap<>() : new HashMap<>(req.customData());
    }

    // Every id that comes from the request must belong to the caller's own company
    private void checkReferences(Long companyId, JobRequest req) {
        if (req.customerId() != null && !customerRepository.existsByIdAndCompanyId(req.customerId(), companyId)) {
            throw new IllegalArgumentException("Invalid customerId");
        }
        if (req.leadId() != null && leadRepository.findByIdAndCompanyId(req.leadId(), companyId).isEmpty()) {
            throw new IllegalArgumentException("Invalid leadId");
        }
        if (req.assignedUserId() != null && !userRepository.existsByIdAndCompanyId(req.assignedUserId(), companyId)) {
            throw new IllegalArgumentException("Invalid assignedUserId");
        }
    }

    private void note(Long companyId, Long jobId, String kind, String content, Long userId) {
        JobNote n = new JobNote();
        n.setCompanyId(companyId);
        n.setJobId(jobId);
        n.setKind(kind);
        n.setContent(content);
        n.setCreatedBy(userId);
        noteRepo.save(n);
    }

    private void movement(Long companyId, Long itemId, int delta, String reason, Long userId) {
        StockMovement m = new StockMovement();
        m.setCompanyId(companyId);
        m.setItemId(itemId);
        m.setDelta(delta);
        m.setReason(reason);
        m.setCreatedBy(userId);
        movements.save(m);
    }

    private static String code(int jobNo) {
        return String.format("JC-%04d", jobNo);
    }

    private Map<Long, JobStatus> statusMap(Long companyId) {
        Map<Long, JobStatus> map = new LinkedHashMap<>();
        for (JobStatus s : statusRepo.findByCompanyIdOrderBySortOrderAsc(companyId)) {
            map.put(s.getId(), s);
        }
        return map;
    }

    private boolean isOverdue(Job j, Map<Long, JobStatus> st, LocalDate today) {
        JobStatus s = st.get(j.getStatusId());
        return j.getDueDate() != null && j.getDueDate().isBefore(today)
                && s != null && s.getKind() == JobKind.OPEN;
    }

    private boolean matches(Job j, String needle) {
        if (j.getTitle().toLowerCase().contains(needle) || String.valueOf(j.getJobNo()).equals(needle)) {
            return true;
        }
        return j.getCustomData().values().stream()
                .anyMatch(v -> v != null && v.toString().toLowerCase().contains(needle));
    }

    private Map<Long, String> userNames(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(AppUser::getId, AppUser::getFullName, (a, b) -> a));
    }

    // full = false hides money and phone numbers (what staff are allowed to see)
    private List<JobResponse> respond(List<Job> list, Map<Long, JobStatus> st, boolean full) {
        Set<Long> customerIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (Job j : list) {
            if (j.getCustomerId() != null) customerIds.add(j.getCustomerId());
            if (j.getAssignedUserId() != null) userIds.add(j.getAssignedUserId());
        }
        Map<Long, Customer> customers = customerIds.isEmpty() ? Map.of()
                : customerRepository.findAllById(customerIds).stream()
                        .collect(Collectors.toMap(Customer::getId, c -> c, (a, b) -> a));
        Map<Long, String> users = userNames(userIds);
        LocalDate today = LocalDate.now();

        return list.stream().map(j -> {
            JobStatus s = st.get(j.getStatusId());
            Customer c = customers.get(j.getCustomerId());
            return new JobResponse(j.getId(), j.getJobNo(), j.getTitle(), j.getDescription(),
                    j.getStatusId(), s == null ? null : s.getName(), s == null ? null : s.getKind(),
                    j.getCustomerId(), c == null ? null : c.getFullName(),
                    full && c != null ? c.getPhone() : null, j.getLeadId(),
                    j.getAssignedUserId(), users.get(j.getAssignedUserId()),
                    full ? j.getEstimateAmount() : null, full ? j.getFinalAmount() : null,
                    j.getDueDate(), isOverdue(j, st, today), j.getCompletedAt(),
                    j.getCustomData(), j.getCreatedAt(), j.getUpdatedAt());
        }).toList();
    }

    private JobDetail detail(Job j, boolean full) {
        Long companyId = j.getCompanyId();
        JobResponse resp = respond(List.of(j), statusMap(companyId), full).get(0);

        List<JobPart> ps = partRepo.findByJobIdAndCompanyIdOrderByIdAsc(j.getId(), companyId);
        BigDecimal total = BigDecimal.ZERO;
        List<PartResponse> partResponses = new java.util.ArrayList<>();
        for (JobPart p : ps) {
            BigDecimal line = p.getUnitPrice().multiply(BigDecimal.valueOf(p.getQuantity()));
            total = total.add(line);
            partResponses.add(new PartResponse(p.getId(), p.getItemId(), p.getItemName(), p.getQuantity(),
                    full ? p.getUnitPrice() : null, full ? line : null));
        }

        List<JobNote> ns = noteRepo.findByJobIdAndCompanyIdOrderByCreatedAtDesc(j.getId(), companyId);
        Map<Long, String> names = userNames(ns.stream().map(JobNote::getCreatedBy)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        List<NoteResponse> noteResponses = ns.stream()
                .map(n -> new NoteResponse(n.getId(), n.getKind(), n.getContent(), n.getCreatedBy(),
                        names.get(n.getCreatedBy()), n.getCreatedAt()))
                .toList();
        return new JobDetail(resp, partResponses, full ? total : null, noteResponses);
    }
}