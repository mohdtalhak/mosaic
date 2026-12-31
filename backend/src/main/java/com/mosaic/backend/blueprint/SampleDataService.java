package com.mosaic.backend.blueprint;

import com.mosaic.backend.activity.Activity;
import com.mosaic.backend.activity.ActivityRepository;
import com.mosaic.backend.activity.ActivityType;
import com.mosaic.backend.appointment.Appointment;
import com.mosaic.backend.appointment.AppointmentRepository;
import com.mosaic.backend.appointment.AppointmentStatus;
import com.mosaic.backend.customer.Customer;
import com.mosaic.backend.customer.CustomerRepository;
import com.mosaic.backend.inventory.InventoryItem;
import com.mosaic.backend.inventory.InventoryItemRepository;
import com.mosaic.backend.inventory.InventoryStatus;
import com.mosaic.backend.inventory.StockMovement;
import com.mosaic.backend.inventory.StockMovementRepository;
import com.mosaic.backend.job.Job;
import com.mosaic.backend.job.JobKind;
import com.mosaic.backend.job.JobNote;
import com.mosaic.backend.job.JobNoteRepository;
import com.mosaic.backend.job.JobRepository;
import com.mosaic.backend.job.JobStatus;
import com.mosaic.backend.job.JobStatusRepository;
import com.mosaic.backend.lead.Lead;
import com.mosaic.backend.lead.LeadRepository;
import com.mosaic.backend.payment.Payment;
import com.mosaic.backend.payment.PaymentMethod;
import com.mosaic.backend.payment.PaymentRepository;
import com.mosaic.backend.payment.PaymentStatus;
import com.mosaic.backend.pipeline.PipelineStage;
import com.mosaic.backend.pipeline.PipelineStageRepository;
import com.mosaic.backend.renewal.Renewal;
import com.mosaic.backend.renewal.RenewalRepository;
import com.mosaic.backend.task.Task;
import com.mosaic.backend.task.TaskRepository;
import com.mosaic.backend.task.TaskStatus;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import com.mosaic.backend.user.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SampleDataService {

    private final LeadRepository leadRepository;
    private final CustomerRepository customerRepository;
    private final PipelineStageRepository stageRepository;
    private final TaskRepository taskRepository;
    private final PaymentRepository paymentRepository;
    private final ActivityRepository activityRepository;
    private final AppUserRepository userRepository;
    private final InventoryItemRepository inventoryRepository;
    private final StockMovementRepository movementRepository;
    private final JobRepository jobRepository;
    private final JobStatusRepository jobStatusRepository;
    private final JobNoteRepository jobNoteRepository;
    private final AppointmentRepository appointmentRepository;
    private final RenewalRepository renewalRepository;
    private final JdbcTemplate jdbc;

    // Returns true if demo records were created. A company that already has data is left alone.
    @Transactional
    public boolean load(Long companyId, Map<String, Object> sample) {
        if (sample == null
                || leadRepository.existsByCompanyId(companyId)
                || customerRepository.countByCompanyId(companyId) > 0) {
            return false;
        }
        List<PipelineStage> stages = stageRepository.findByCompanyIdOrderBySortOrderAsc(companyId);
        if (stages.isEmpty()) {
            return false;
        }
        Long ownerId = userRepository.findFirstByCompanyIdAndRoleOrderByIdAsc(companyId, Role.OWNER)
                .map(AppUser::getId).orElse(null);
        PipelineStage firstStage = stages.get(0);
        Map<String, PipelineStage> stageByName = new HashMap<>();
        for (PipelineStage s : stages) {
            stageByName.put(s.getName().toLowerCase(), s);
        }
        Instant now = Instant.now();

        // ids of everything we create, so we can mark them as demo data at the end
        List<Long> sampleCustomers = new ArrayList<>();
        List<Long> sampleLeads = new ArrayList<>();
        List<Long> sampleTasks = new ArrayList<>();
        List<Long> samplePayments = new ArrayList<>();
        List<Long> sampleItems = new ArrayList<>();
        List<Long> sampleJobs = new ArrayList<>();
        List<Long> sampleAppointments = new ArrayList<>();
        List<Long> sampleRenewals = new ArrayList<>();

        Map<String, Long> customerIds = new HashMap<>();
        for (Map<String, Object> m : items(sample, "customers")) {
            Customer c = new Customer();
            c.setCompanyId(companyId);
            c.setFullName(str(m, "name"));
            c.setEmail(str(m, "email"));
            c.setPhone(str(m, "phone"));
            c.setSource(str(m, "source"));
            c.setCustomData(custom(m));
            c.setCreatedAt(now.minus(num(m, "daysAgo", 5), ChronoUnit.DAYS));
            c = customerRepository.save(c);
            customerIds.put(c.getFullName(), c.getId());
            sampleCustomers.add(c.getId());
            activity(companyId, null, c.getId(), ActivityType.CREATED, "Customer created",
                    ownerId, c.getCreatedAt());
        }

        Map<String, Long> leadIds = new HashMap<>();
        for (Map<String, Object> m : items(sample, "leads")) {
            PipelineStage stage = stageByName.getOrDefault(
                    String.valueOf(m.get("stage")).toLowerCase(), firstStage);
            int created = num(m, "daysAgo", 1);
            int touched = num(m, "touchedDaysAgo", created);

            Lead l = new Lead();
            l.setCompanyId(companyId);
            l.setFullName(str(m, "name"));
            l.setEmail(str(m, "email"));
            l.setPhone(str(m, "phone"));
            l.setSource(str(m, "source"));
            l.setStageId(stage.getId());
            l.setAssignedUserId(ownerId);
            l.setCustomerId(customerIds.get(str(m, "customer")));
            l.setCustomData(custom(m));
            l.setCreatedAt(now.minus(created, ChronoUnit.DAYS));
            l.setUpdatedAt(now.minus(touched, ChronoUnit.DAYS));
            l = leadRepository.save(l);
            leadIds.put(l.getFullName(), l.getId());
            sampleLeads.add(l.getId());

            activity(companyId, l.getId(), null, ActivityType.CREATED, "Lead created",
                    ownerId, l.getCreatedAt());
            String note = str(m, "note");
            if (note != null) {
                activity(companyId, l.getId(), null, ActivityType.NOTE, note,
                        ownerId, l.getCreatedAt().plus(10, ChronoUnit.MINUTES));
            }
            if (!stage.getId().equals(firstStage.getId())) {
                activity(companyId, l.getId(), null, ActivityType.STAGE_CHANGED,
                        "Moved from " + firstStage.getName() + " to " + stage.getName(),
                        ownerId, l.getUpdatedAt());
            }
        }

        for (Map<String, Object> m : items(sample, "tasks")) {
            Task t = new Task();
            t.setCompanyId(companyId);
            t.setTitle(str(m, "title"));
            t.setDueDate(LocalDate.now().plusDays(num(m, "dueInDays", 1)));
            t.setStatus("DONE".equalsIgnoreCase(str(m, "status")) ? TaskStatus.DONE : TaskStatus.OPEN);
            t.setAssignedUserId(ownerId);
            t.setLeadId(leadIds.get(str(m, "lead")));
            t.setCreatedBy(ownerId);
            sampleTasks.add(taskRepository.save(t).getId());
        }

        for (Map<String, Object> m : items(sample, "payments")) {
            Payment p = new Payment();
            p.setCompanyId(companyId);
            p.setCustomerId(customerIds.get(str(m, "customer")));
            p.setLeadId(leadIds.get(str(m, "lead")));
            p.setAmount(new BigDecimal(String.valueOf(m.get("amount"))));
            p.setNote(str(m, "note"));
            p.setCreatedBy(ownerId);
            if ("RECEIVED".equalsIgnoreCase(str(m, "status"))) {
                p.setStatus(PaymentStatus.RECEIVED);
                p.setMethod(PaymentMethod.valueOf(str(m, "method")));
                p.setPaidDate(LocalDate.now().minusDays(num(m, "paidDaysAgo", 0)));
            } else {
                p.setStatus(PaymentStatus.PENDING);
                p.setDueDate(LocalDate.now().plusDays(num(m, "dueInDays", 7)));
            }
            samplePayments.add(paymentRepository.save(p).getId());
        }

        // Stock items (cars, parts, products...). "reservedFor" names a demo lead.
        for (Map<String, Object> m : items(sample, "items")) {
            InventoryItem it = new InventoryItem();
            it.setCompanyId(companyId);
            it.setName(str(m, "name"));
            it.setSku(str(m, "sku"));
            it.setCategory(str(m, "category"));
            it.setQuantity(num(m, "quantity", 1));
            it.setUnitPrice(m.get("price") == null ? BigDecimal.ZERO
                    : new BigDecimal(String.valueOf(m.get("price"))));
            it.setLowStockAt(num(m, "lowStockAt", 0));
            it.setStatus(m.get("status") == null ? InventoryStatus.AVAILABLE
                    : InventoryStatus.valueOf(str(m, "status").toUpperCase()));
            it.setReservedLeadId(leadIds.get(str(m, "reservedFor")));
            it.setNotes(str(m, "notes"));
            it.setCustomData(custom(m));
            it.setCreatedAt(now.minus(num(m, "daysAgo", 10), ChronoUnit.DAYS));
            it = inventoryRepository.save(it);
            sampleItems.add(it.getId());
            if (it.getQuantity() > 0) {
                StockMovement mv = new StockMovement();
                mv.setCompanyId(companyId);
                mv.setItemId(it.getId());
                mv.setDelta(it.getQuantity());
                mv.setReason("Opening stock");
                mv.setCreatedBy(ownerId);
                movementRepository.save(mv);
            }
        }

        // Job cards (service jobs, repairs...). Statuses come from the template, applied just before this.
        List<JobStatus> jobStatusList = jobStatusRepository.findByCompanyIdOrderBySortOrderAsc(companyId);
        if (!jobStatusList.isEmpty()) {
            Map<String, JobStatus> jobStatusByName = new HashMap<>();
            for (JobStatus s : jobStatusList) {
                jobStatusByName.put(s.getName().toLowerCase(), s);
            }
            int nextJobNo = jobRepository.maxJobNo(companyId);
            for (Map<String, Object> m : items(sample, "jobs")) {
                JobStatus js = jobStatusByName.getOrDefault(
                        String.valueOf(m.get("status")).toLowerCase(), jobStatusList.get(0));
                int created = num(m, "daysAgo", 1);
                Job j = new Job();
                j.setCompanyId(companyId);
                j.setJobNo(++nextJobNo);
                j.setTitle(str(m, "title"));
                j.setDescription(str(m, "description"));
                j.setStatusId(js.getId());
                j.setCustomerId(customerIds.get(str(m, "customer")));
                j.setAssignedUserId(ownerId);
                j.setEstimateAmount(decimal(m, "estimate"));
                j.setFinalAmount(decimal(m, "finalAmount"));
                j.setDueDate(m.get("dueInDays") == null ? null
                        : LocalDate.now().plusDays(num(m, "dueInDays", 0)));
                if (js.getKind() == JobKind.DONE) {
                    j.setCompletedAt(now.minus(num(m, "touchedDaysAgo", Math.max(created - 1, 0)), ChronoUnit.DAYS));
                }
                j.setCustomData(custom(m));
                j.setCreatedBy(ownerId);
                j.setCreatedAt(now.minus(created, ChronoUnit.DAYS));
                j.setUpdatedAt(now.minus(num(m, "touchedDaysAgo", created), ChronoUnit.DAYS));
                j = jobRepository.save(j);
                sampleJobs.add(j.getId());

                jobNote(companyId, j.getId(), "STATUS", "Job created", ownerId, j.getCreatedAt());
                String note = str(m, "note");
                if (note != null) {
                    jobNote(companyId, j.getId(), "NOTE", note, ownerId, j.getCreatedAt().plus(15, ChronoUnit.MINUTES));
                }
            }
        }

        // Appointments (test drives, visits...). "inDays" is days from today (negative means in the past),
        // "at" is the time like "11:00". "lead" and "customer" name demo records.
        for (Map<String, Object> m : items(sample, "appointments")) {
            Appointment a = new Appointment();
            a.setCompanyId(companyId);
            a.setTitle(str(m, "title"));
            a.setType(str(m, "type"));
            a.setStartsAt(LocalDate.now().plusDays(num(m, "inDays", 0))
                    .atTime(LocalTime.parse(m.get("at") == null ? "10:00" : str(m, "at"))));
            a.setDurationMin(num(m, "durationMin", 30));
            a.setStatus(m.get("status") == null ? AppointmentStatus.SCHEDULED
                    : AppointmentStatus.valueOf(str(m, "status").toUpperCase()));
            a.setCustomerId(customerIds.get(str(m, "customer")));
            a.setLeadId(leadIds.get(str(m, "lead")));
            a.setAssignedUserId(ownerId);
            a.setLocation(str(m, "location"));
            a.setNotes(str(m, "note"));
            a.setCustomData(custom(m));
            a.setCreatedBy(ownerId);
            a.setCreatedAt(now.minus(1, ChronoUnit.DAYS));
            sampleAppointments.add(appointmentRepository.save(a).getId());
        }

        // Renewals (insurance, next service, warranty...). The reminder task is created by the 8:05 job,
        // and "clear demo data" removes it again.
        for (Map<String, Object> m : items(sample, "renewals")) {
            Renewal r = new Renewal();
            r.setCompanyId(companyId);
            r.setTitle(str(m, "title"));
            r.setKind(str(m, "kind"));
            r.setDueDate(LocalDate.now().plusDays(num(m, "dueInDays", 30)));
            r.setCustomerId(customerIds.get(str(m, "customer")));
            r.setLeadId(leadIds.get(str(m, "lead")));
            r.setRemindDaysBefore(num(m, "remindDaysBefore", 7));
            r.setRepeatMonths(m.get("repeatMonths") instanceof Number n ? n.intValue() : null);
            r.setNotes(str(m, "notes"));
            r.setCreatedBy(ownerId);
            r.setCreatedAt(now.minus(1, ChronoUnit.DAYS));
            sampleRenewals.add(renewalRepository.save(r).getId());
        }

        // Make sure every insert is written, then mark all of it as demo data
        leadRepository.flush();
        mark("customer", companyId, sampleCustomers);
        mark("lead", companyId, sampleLeads);
        mark("task", companyId, sampleTasks);
        mark("payment", companyId, samplePayments);
        mark("inventory_item", companyId, sampleItems);
        mark("job", companyId, sampleJobs);
        mark("appointment", companyId, sampleAppointments);
        mark("renewal", companyId, sampleRenewals);
        return true;
    }

    private void mark(String table, Long companyId, List<Long> ids) {
        if (ids.isEmpty()) {
            return;
        }
        jdbc.batchUpdate("update " + table + " set is_sample = true where id = ? and company_id = ?",
                ids.stream().map(id -> new Object[]{id, companyId}).toList());
    }

    private void activity(Long companyId, Long leadId, Long customerId, ActivityType type,
                          String content, Long userId, Instant at) {
        Activity a = new Activity();
        a.setCompanyId(companyId);
        a.setLeadId(leadId);
        a.setCustomerId(customerId);
        a.setType(type);
        a.setContent(content);
        a.setCreatedBy(userId);
        a.setCreatedAt(at);
        activityRepository.save(a);
    }

    private void jobNote(Long companyId, Long jobId, String kind, String content, Long userId, Instant at) {
        JobNote n = new JobNote();
        n.setCompanyId(companyId);
        n.setJobId(jobId);
        n.setKind(kind);
        n.setContent(content);
        n.setCreatedBy(userId);
        n.setCreatedAt(at);
        jobNoteRepository.save(n);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> items(Map<String, Object> sample, String key) {
        Object value = sample.get(key);
        return value == null ? List.of() : (List<Map<String, Object>>) value;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> custom(Map<String, Object> m) {
        Object value = m.get("custom");
        return value == null ? new HashMap<>() : new HashMap<>((Map<String, Object>) value);
    }

    private static String str(Map<String, Object> m, String key) {
        Object value = m.get(key);
        return value == null ? null : value.toString();
    }

    private static int num(Map<String, Object> m, String key, int fallback) {
        return m.get(key) instanceof Number n ? n.intValue() : fallback;
    }

    private static BigDecimal decimal(Map<String, Object> m, String key) {
        return m.get(key) == null ? null : new BigDecimal(String.valueOf(m.get(key)));
    }
}