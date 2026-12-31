package com.mosaic.backend.renewal;

import com.mosaic.backend.blueprint.TemplateSettings;
import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.customer.Customer;
import com.mosaic.backend.customer.CustomerRepository;
import com.mosaic.backend.inventory.InventoryItem;
import com.mosaic.backend.inventory.InventoryItemRepository;
import com.mosaic.backend.job.Job;
import com.mosaic.backend.job.JobRepository;
import com.mosaic.backend.lead.LeadRepository;
import com.mosaic.backend.notification.NotificationService;
import com.mosaic.backend.renewal.RenewalDtos.*;
import com.mosaic.backend.task.Task;
import com.mosaic.backend.task.TaskRepository;
import com.mosaic.backend.task.TaskStatus;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import com.mosaic.backend.user.Role;
import com.mosaic.backend.workspace.WorkspaceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RenewalService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final RenewalRepository repo;
    private final CustomerRepository customerRepository;
    private final LeadRepository leadRepository;
    private final AppUserRepository userRepository;
    private final InventoryItemRepository inventory;
    private final JobRepository jobRepository;
    private final TaskRepository taskRepository;
    private final WorkspaceService workspaceService;
    private final NotificationService notifications;
    private final TemplateSettings templateSettings;

    @Value("${mosaic.timezone:Asia/Kolkata}")
    private String timezone;

    // ---------- reading ----------

    public List<String> types() {
        return templateSettings.strings(TenantContext.get(), "renewalTypes");
    }

    public List<RenewalResponse> list(RenewalStatus status, boolean overdue, Integer dueWithinDays,
                                      Long customerId, Long assignedUserId, boolean mine, String q, Long userId) {
        LocalDate today = today();
        Long assignee = mine ? userId : assignedUserId;
        String needle = q == null || q.isBlank() ? null : q.trim().toLowerCase();

        List<Renewal> found = repo.findByCompanyIdOrderByDueDateAsc(TenantContext.get()).stream()
                .filter(r -> status == null || status == r.getStatus())
                .filter(r -> !overdue || (r.getStatus() == RenewalStatus.OPEN && r.getDueDate().isBefore(today)))
                .filter(r -> dueWithinDays == null || (r.getStatus() == RenewalStatus.OPEN
                        && !r.getDueDate().isAfter(today.plusDays(dueWithinDays))))
                .filter(r -> customerId == null || customerId.equals(r.getCustomerId()))
                .filter(r -> assignee == null || assignee.equals(r.getAssignedUserId()))
                .filter(r -> needle == null || r.getTitle().toLowerCase().contains(needle)
                        || (r.getKind() != null && r.getKind().toLowerCase().contains(needle)))
                .toList();
        return respond(found);
    }

    public RenewalResponse get(Long id) {
        return respond(List.of(find(id))).get(0);
    }

    public RenewalSummary summary() {
        LocalDate today = today();
        Instant cutoff = Instant.now().minus(30, ChronoUnit.DAYS);
        int open = 0, overdue = 0, in7 = 0, in30 = 0, done = 0;
        for (Renewal r : repo.findByCompanyIdOrderByDueDateAsc(TenantContext.get())) {
            if (r.getStatus() == RenewalStatus.OPEN) {
                open++;
                if (r.getDueDate().isBefore(today)) overdue++;
                else {
                    if (!r.getDueDate().isAfter(today.plusDays(7))) in7++;
                    if (!r.getDueDate().isAfter(today.plusDays(30))) in30++;
                }
            } else if (r.getStatus() == RenewalStatus.DONE && r.getCompletedAt() != null
                    && r.getCompletedAt().isAfter(cutoff)) {
                done++;
            }
        }
        return new RenewalSummary(open, overdue, in7, in30, done);
    }

    // ---------- writing ----------

    @Transactional
    public RenewalResponse create(RenewalRequest req, Long userId) {
        Long companyId = TenantContext.get();
        checkReferences(companyId, req);
        Renewal r = new Renewal();
        r.setCompanyId(companyId);              // from the token, never from the request
        r.setCreatedBy(userId);
        apply(r, req);
        return respond(List.of(repo.save(r))).get(0);
    }

    @Transactional
    public RenewalResponse update(Long id, RenewalRequest req) {
        Renewal r = find(id);
        checkReferences(r.getCompanyId(), req);
        // a new due date means the reminder should fire again
        if (!req.dueDate().equals(r.getDueDate())) {
            r.setRemindedOn(null);
        }
        apply(r, req);
        return respond(List.of(repo.save(r))).get(0);
    }

    // Closes the renewal. If it repeats, the next one is created straight away.
    @Transactional
    public DoneResult markDone(Long id, Long userId) {
        Renewal r = find(id);
        if (r.getStatus() != RenewalStatus.OPEN) {
            throw new IllegalArgumentException("This renewal is already closed");
        }
        r.setStatus(RenewalStatus.DONE);
        r.setCompletedAt(Instant.now());
        touch(r);
        r = repo.save(r);

        Renewal next = null;
        if (r.getRepeatMonths() != null) {
            LocalDate today = today();
            LocalDate due = r.getDueDate().plusMonths(r.getRepeatMonths());
            while (!due.isAfter(today)) {       // a very late renewal must not create a next one in the past
                due = due.plusMonths(r.getRepeatMonths());
            }
            next = new Renewal();
            next.setCompanyId(r.getCompanyId());
            next.setTitle(r.getTitle());
            next.setKind(r.getKind());
            next.setDueDate(due);
            next.setCustomerId(r.getCustomerId());
            next.setLeadId(r.getLeadId());
            next.setItemId(r.getItemId());
            next.setAssignedUserId(r.getAssignedUserId());
            next.setRemindDaysBefore(r.getRemindDaysBefore());
            next.setRepeatMonths(r.getRepeatMonths());
            next.setNotes(r.getNotes());
            next.setCreatedBy(userId);
            next = repo.save(next);
        }
        List<RenewalResponse> out = respond(next == null ? List.of(r) : List.of(r, next));
        return new DoneResult(out.get(0), next == null ? null : out.get(1));
    }

    @Transactional
    public RenewalResponse dismiss(Long id) {
        Renewal r = find(id);
        if (r.getStatus() != RenewalStatus.OPEN) {
            throw new IllegalArgumentException("This renewal is already closed");
        }
        r.setStatus(RenewalStatus.DISMISSED);
        r.setCompletedAt(Instant.now());
        touch(r);
        return respond(List.of(repo.save(r))).get(0);
    }

    @Transactional
    public void delete(Long id) {
        repo.delete(find(id));
    }

    // ---------- automatic ----------

    /**
     * Called by the 8:05 morning job. For every open renewal whose reminder window has started:
     * creates a task for the assignee (or the owner) and a bell alert, once.
     */
    @Transactional
    public void processReminders(Long companyId, LocalDate today) {
        List<Renewal> due = repo.findDueForReminder(companyId, today);
        if (due.isEmpty()) {
            return;
        }
        Long ownerId = userRepository.findFirstByCompanyIdAndRoleOrderByIdAsc(companyId, Role.OWNER)
                .map(AppUser::getId).orElse(null);
        for (Renewal r : due) {
            Long assignee = r.getAssignedUserId() != null ? r.getAssignedUserId() : ownerId;
            String who = r.getCustomerId() == null ? "" : customerRepository.findById(r.getCustomerId())
                    .map(c -> " for " + c.getFullName()).orElse("");

            if (assignee != null) {
                Task t = new Task();
                t.setCompanyId(companyId);
                t.setTitle(cut("Renewal: " + r.getTitle() + who, 150));
                t.setDueDate(r.getDueDate().isBefore(today) ? today : r.getDueDate());
                t.setStatus(TaskStatus.OPEN);
                t.setAssignedUserId(assignee);
                t.setLeadId(r.getLeadId());
                t.setCreatedBy(ownerId);
                r.setTaskId(taskRepository.save(t).getId());
            }
            r.setRemindedOn(today);
            repo.save(r);

            String title = "Renewal due: " + r.getTitle();
            String body = "Due " + r.getDueDate().format(DAY) + who;
            String key = "renewal-" + r.getId();
            if (assignee != null) {
                notifications.toUser(companyId, assignee, "RENEWAL_DUE", title, body, "RENEWAL", r.getId(), key);
            }
            notifications.toManagers(companyId, assignee, "RENEWAL_DUE", title, body, "RENEWAL", r.getId(), key);
        }
    }

    /**
     * Called when a job moves to a DONE status. Applies the template's renewalRules, for example
     * "after a periodic service, remind about the next service in 6 months". It runs in its own
     * transaction, so a problem here can never undo the job's status change.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onJobDone(Job job) {
        Long companyId = job.getCompanyId();
        if (!workspaceService.isEnabled(companyId, "RENEWALS")) {
            return;
        }
        LocalDate today = today();
        for (Map<String, Object> rule : templateSettings.maps(companyId, "renewalRules")) {
            if (!(rule.get("title") instanceof String title) || !ruleMatches(rule, job)
                    || repo.existsByCompanyIdAndJobIdAndTitle(companyId, job.getId(), title)) {
                continue;
            }
            Renewal r = new Renewal();
            r.setCompanyId(companyId);
            r.setTitle(cut(title, 200));
            r.setKind(rule.get("kind") instanceof String k ? cut(k, 60) : null);
            r.setDueDate(dueFor(rule, job, today));
            r.setCustomerId(job.getCustomerId());
            r.setLeadId(job.getLeadId());
            r.setJobId(job.getId());
            r.setRemindDaysBefore(number(rule.get("remindDaysBefore"), 7));
            r.setNotes(String.format("Created automatically when job JC-%04d was completed", job.getJobNo()));
            r.setCreatedBy(job.getCreatedBy());
            repo.save(r);
        }
    }

    // ---------- helpers ----------

    private boolean ruleMatches(Map<String, Object> rule, Job job) {
        if (!(rule.get("matchField") instanceof String field)) {
            return true;                        // no condition, so every finished job counts
        }
        Object value = job.getCustomData().get(field);
        if (value == null || !(rule.get("matchValues") instanceof List<?> allowed)) {
            return false;
        }
        return allowed.stream().anyMatch(a -> String.valueOf(a).equalsIgnoreCase(String.valueOf(value)));
    }

    // The date typed on the job (for example "Next service due") wins, otherwise today + afterMonths
    private LocalDate dueFor(Map<String, Object> rule, Job job, LocalDate today) {
        if (rule.get("dateField") instanceof String field && job.getCustomData().get(field) != null) {
            try {
                LocalDate typed = LocalDate.parse(String.valueOf(job.getCustomData().get(field)));
                if (typed.isAfter(today)) {
                    return typed;
                }
            } catch (Exception ignored) {
                // not a date, so use the rule's own months below
            }
        }
        return today.plusMonths(number(rule.get("afterMonths"), 6));
    }

    private static int number(Object value, int fallback) {
        return value instanceof Number n ? n.intValue() : fallback;
    }

    private Renewal find(Long id) {
        return repo.findByIdAndCompanyId(id, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Renewal not found"));
    }

    private void apply(Renewal r, RenewalRequest req) {
        r.setTitle(req.title().trim());
        r.setKind(req.kind() == null || req.kind().isBlank() ? null : req.kind().trim());
        r.setDueDate(req.dueDate());
        r.setCustomerId(req.customerId());
        r.setLeadId(req.leadId());
        r.setItemId(req.itemId());
        r.setJobId(req.jobId());
        r.setAssignedUserId(req.assignedUserId());
        r.setRemindDaysBefore(req.remindDaysBefore() == null ? 7 : req.remindDaysBefore());
        r.setRepeatMonths(req.repeatMonths());
        r.setNotes(req.notes() == null || req.notes().isBlank() ? null : req.notes().trim());
        touch(r);
    }

    private void touch(Renewal r) {
        r.setUpdatedAt(Instant.now());
        r.setSample(false);                     // a changed demo renewal now belongs to the owner
    }

    // Every id that comes from the request must belong to the caller's own company
    private void checkReferences(Long companyId, RenewalRequest req) {
        if (req.customerId() != null && !customerRepository.existsByIdAndCompanyId(req.customerId(), companyId)) {
            throw new IllegalArgumentException("Invalid customerId");
        }
        if (req.leadId() != null && leadRepository.findByIdAndCompanyId(req.leadId(), companyId).isEmpty()) {
            throw new IllegalArgumentException("Invalid leadId");
        }
        if (req.itemId() != null && inventory.findByIdAndCompanyId(req.itemId(), companyId).isEmpty()) {
            throw new IllegalArgumentException("Invalid itemId");
        }
        if (req.jobId() != null && jobRepository.findByIdAndCompanyId(req.jobId(), companyId).isEmpty()) {
            throw new IllegalArgumentException("Invalid jobId");
        }
        if (req.assignedUserId() != null && !userRepository.existsByIdAndCompanyId(req.assignedUserId(), companyId)) {
            throw new IllegalArgumentException("Invalid assignedUserId");
        }
    }

    private LocalDate today() {
        return LocalDate.now(ZoneId.of(timezone));
    }

    private static String cut(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    private List<RenewalResponse> respond(List<Renewal> list) {
        Set<Long> customerIds = new HashSet<>();
        Set<Long> itemIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (Renewal r : list) {
            if (r.getCustomerId() != null) customerIds.add(r.getCustomerId());
            if (r.getItemId() != null) itemIds.add(r.getItemId());
            if (r.getAssignedUserId() != null) userIds.add(r.getAssignedUserId());
        }
        Map<Long, Customer> customers = customerIds.isEmpty() ? Map.of()
                : customerRepository.findAllById(customerIds).stream()
                        .collect(Collectors.toMap(Customer::getId, c -> c, (a, b) -> a));
        Map<Long, String> items = itemIds.isEmpty() ? Map.of()
                : inventory.findAllById(itemIds).stream()
                        .collect(Collectors.toMap(InventoryItem::getId, InventoryItem::getName, (a, b) -> a));
        Map<Long, String> users = userIds.isEmpty() ? Map.of()
                : userRepository.findAllById(userIds).stream()
                        .collect(Collectors.toMap(AppUser::getId, AppUser::getFullName, (a, b) -> a));
        LocalDate today = today();

        return list.stream().map(r -> {
            Customer c = customers.get(r.getCustomerId());
            long daysLeft = ChronoUnit.DAYS.between(today, r.getDueDate());
            return new RenewalResponse(r.getId(), r.getTitle(), r.getKind(), r.getDueDate(),
                    daysLeft, r.getStatus() == RenewalStatus.OPEN && daysLeft < 0, r.getStatus(),
                    r.getCustomerId(), c == null ? null : c.getFullName(), c == null ? null : c.getPhone(),
                    r.getLeadId(), r.getItemId(), items.get(r.getItemId()), r.getJobId(),
                    r.getAssignedUserId(), users.get(r.getAssignedUserId()),
                    r.getRemindDaysBefore(), r.getRepeatMonths(), r.getNotes(),
                    r.getTaskId(), r.getRemindedOn(), r.getCompletedAt(), r.getCreatedAt());
        }).toList();
    }
}