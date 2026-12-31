package com.mosaic.backend.appointment;

import com.mosaic.backend.appointment.AppointmentDtos.*;
import com.mosaic.backend.blueprint.TemplateSettings;
import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.customer.Customer;
import com.mosaic.backend.customer.CustomerRepository;
import com.mosaic.backend.customfield.CustomFieldValidator;
import com.mosaic.backend.customfield.EntityType;
import com.mosaic.backend.lead.Lead;
import com.mosaic.backend.lead.LeadRepository;
import com.mosaic.backend.notification.NotificationService;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);

    private final AppointmentRepository repo;
    private final CustomerRepository customerRepository;
    private final LeadRepository leadRepository;
    private final AppUserRepository userRepository;
    private final CustomFieldValidator fieldValidator;
    private final NotificationService notifications;
    private final TemplateSettings templateSettings;

    @Value("${mosaic.timezone:Asia/Kolkata}")
    private String timezone;

    // ---------- reading ----------

    // The kinds of appointment this template offers (Test drive, Site visit...). The frontend can show them as a dropdown.
    public List<String> types() {
        return templateSettings.strings(TenantContext.get(), "appointmentTypes");
    }

    // Staff always see only their own appointments, whatever filter they send
    public List<AppointmentResponse> list(LocalDate from, LocalDate to, AppointmentStatus status,
                                          Long assignedUserId, Long customerId, boolean mine, String q,
                                          Long userId, boolean staff) {
        Long companyId = TenantContext.get();
        LocalDateTime start = from == null ? LocalDateTime.of(2000, 1, 1, 0, 0) : from.atStartOfDay();
        LocalDateTime end = to == null ? LocalDateTime.of(2100, 1, 1, 0, 0) : to.plusDays(1).atStartOfDay();
        Long assignee = (staff || mine) ? userId : assignedUserId;
        String needle = q == null || q.isBlank() ? null : q.trim().toLowerCase();

        List<Appointment> found = repo
                .findByCompanyIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(companyId, start, end)
                .stream()
                .filter(a -> status == null || status == a.getStatus())
                .filter(a -> assignee == null || assignee.equals(a.getAssignedUserId()))
                .filter(a -> customerId == null || customerId.equals(a.getCustomerId()))
                .filter(a -> needle == null || matches(a, needle))
                .toList();
        return respond(found, !staff);
    }

    public List<AppointmentResponse> today(Long userId, boolean staff) {
        LocalDate d = now().toLocalDate();
        return list(d, d, null, null, null, false, null, userId, staff);
    }

    public AppointmentResponse get(Long id, Long userId, boolean staff) {
        return respond(List.of(find(id, userId, staff)), !staff).get(0);
    }

    public AppointmentSummary summary(Long userId, boolean staff) {
        Long companyId = TenantContext.get();
        LocalDateTime now = now();
        LocalDate today = now.toLocalDate();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();
        LocalDateTime weekEnd = today.plusDays(8).atStartOfDay();
        LocalDateTime monthStart = today.minusDays(30).atStartOfDay();

        int todayCount = 0, todayDone = 0, next7 = 0, needs = 0, noShow = 0;
        for (Appointment a : repo.findByCompanyIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(
                companyId, monthStart, weekEnd)) {
            if (staff && !userId.equals(a.getAssignedUserId())) {
                continue;
            }
            LocalDateTime s = a.getStartsAt();
            if (!s.isBefore(dayStart) && s.isBefore(dayEnd)) {
                todayCount++;
                if (a.getStatus() == AppointmentStatus.DONE) todayDone++;
            }
            if (a.getStatus() == AppointmentStatus.SCHEDULED && !s.isBefore(dayEnd)) next7++;
            if (needsOutcome(a, now)) needs++;
            if (a.getStatus() == AppointmentStatus.NO_SHOW) noShow++;
        }
        return new AppointmentSummary(todayCount, todayDone, next7, needs, noShow);
    }

    // ---------- writing ----------

    @Transactional
    public AppointmentResponse create(AppointmentRequest req, Long userId, boolean force) {
        Long companyId = TenantContext.get();
        checkReferences(companyId, req);
        Map<String, Object> data = customData(req);
        fieldValidator.validate(EntityType.APPOINTMENT, data);
        int duration = req.durationMin() == null ? 30 : req.durationMin();
        if (!force) {
            checkClash(companyId, req.assignedUserId(), req.startsAt(), duration, null);
        }

        Appointment a = new Appointment();
        a.setCompanyId(companyId);              // from the token, never from the request
        a.setCreatedBy(userId);
        apply(a, req, data, duration);
        a = repo.save(a);
        notifyAssigned(a, null, userId);
        return respond(List.of(a), true).get(0);
    }

    @Transactional
    public AppointmentResponse update(Long id, AppointmentRequest req, Long userId, boolean force) {
        Appointment a = find(id, userId, false);
        Long companyId = a.getCompanyId();
        checkReferences(companyId, req);
        Map<String, Object> data = customData(req);
        fieldValidator.validate(EntityType.APPOINTMENT, data);
        int duration = req.durationMin() == null ? a.getDurationMin() : req.durationMin();
        if (!force && a.getStatus() == AppointmentStatus.SCHEDULED) {
            checkClash(companyId, req.assignedUserId(), req.startsAt(), duration, a.getId());
        }
        Long before = a.getAssignedUserId();
        apply(a, req, data, duration);
        a = repo.save(a);
        notifyAssigned(a, before, userId);
        return respond(List.of(a), true).get(0);
    }

    @Transactional
    public AppointmentResponse changeStatus(Long id, AppointmentStatus status, Long userId, boolean staff) {
        Appointment a = find(id, userId, staff);
        a.setStatus(status);
        touch(a);
        return respond(List.of(repo.save(a)), !staff).get(0);
    }

    // Moving an appointment (even a cancelled or no-show one) puts it back to SCHEDULED
    @Transactional
    public AppointmentResponse reschedule(Long id, RescheduleRequest req, Long userId, boolean force) {
        Appointment a = find(id, userId, false);
        int duration = req.durationMin() == null ? a.getDurationMin() : req.durationMin();
        if (!force) {
            checkClash(a.getCompanyId(), a.getAssignedUserId(), req.startsAt(), duration, a.getId());
        }
        a.setStartsAt(req.startsAt().withSecond(0).withNano(0));
        a.setDurationMin(duration);
        a.setStatus(AppointmentStatus.SCHEDULED);
        touch(a);
        a = repo.save(a);
        Long to = a.getAssignedUserId();
        if (to != null && !to.equals(userId)) {
            notifications.toUser(a.getCompanyId(), to, "APPOINTMENT_RESCHEDULED",
                    "Appointment moved: " + a.getTitle(), a.getStartsAt().format(WHEN),
                    "APPOINTMENT", a.getId(), null);
        }
        return respond(List.of(a), true).get(0);
    }

    @Transactional
    public void delete(Long id) {
        repo.delete(find(id, null, false));
    }

    // ---------- helpers ----------

    private Appointment find(Long id, Long userId, boolean staff) {
        Appointment a = repo.findByIdAndCompanyId(id, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
        // staff cannot even see that other people's appointments exist
        if (staff && !Objects.equals(userId, a.getAssignedUserId())) {
            throw new ResourceNotFoundException("Appointment not found");
        }
        return a;
    }

    // Two scheduled appointments for the same person must not overlap, unless the caller says force=true
    private void checkClash(Long companyId, Long assignee, LocalDateTime start, int duration, Long ignoreId) {
        if (assignee == null) {
            return;
        }
        LocalDateTime from = start.withSecond(0).withNano(0);
        LocalDateTime to = from.plusMinutes(duration);
        for (Appointment o : repo.findByCompanyIdAndAssignedUserIdAndStatusAndStartsAtGreaterThanEqualAndStartsAtLessThan(
                companyId, assignee, AppointmentStatus.SCHEDULED, from.minusMinutes(480), to)) {
            if (o.getId().equals(ignoreId)) {
                continue;
            }
            LocalDateTime oEnd = o.getStartsAt().plusMinutes(o.getDurationMin());
            if (o.getStartsAt().isBefore(to) && oEnd.isAfter(from)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "This person already has \"" + o.getTitle() + "\" at " + o.getStartsAt().format(WHEN)
                                + ". Send force=true to book it anyway");
            }
        }
    }

    private void notifyAssigned(Appointment a, Long previousAssignee, Long actorId) {
        Long to = a.getAssignedUserId();
        if (to == null || to.equals(actorId) || to.equals(previousAssignee)
                || a.getStatus() != AppointmentStatus.SCHEDULED) {
            return;
        }
        notifications.toUser(a.getCompanyId(), to, "APPOINTMENT_ASSIGNED",
                "Appointment: " + a.getTitle(), a.getStartsAt().format(WHEN), "APPOINTMENT", a.getId(), null);
    }

    private void apply(Appointment a, AppointmentRequest req, Map<String, Object> data, int duration) {
        a.setTitle(req.title().trim());
        a.setType(blank(req.type()));
        a.setStartsAt(req.startsAt().withSecond(0).withNano(0));
        a.setDurationMin(duration);
        a.setCustomerId(req.customerId());
        a.setLeadId(req.leadId());
        a.setAssignedUserId(req.assignedUserId());
        a.setLocation(blank(req.location()));
        a.setNotes(blank(req.notes()));
        a.setCustomData(data);
        touch(a);
    }

    private void touch(Appointment a) {
        a.setUpdatedAt(Instant.now());
        a.setSample(false);                     // a changed demo appointment now belongs to the owner
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private Map<String, Object> customData(AppointmentRequest req) {
        return req.customData() == null ? new HashMap<>() : new HashMap<>(req.customData());
    }

    // Every id that comes from the request must belong to the caller's own company
    private void checkReferences(Long companyId, AppointmentRequest req) {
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

    private LocalDateTime now() {
        return LocalDateTime.now(ZoneId.of(timezone));
    }

    // Still SCHEDULED although it ended already: somebody needs to say how it went
    private static boolean needsOutcome(Appointment a, LocalDateTime now) {
        return a.getStatus() == AppointmentStatus.SCHEDULED
                && a.getStartsAt().plusMinutes(a.getDurationMin()).isBefore(now);
    }

    private boolean matches(Appointment a, String needle) {
        if (a.getTitle().toLowerCase().contains(needle)
                || (a.getType() != null && a.getType().toLowerCase().contains(needle))
                || (a.getLocation() != null && a.getLocation().toLowerCase().contains(needle))) {
            return true;
        }
        return a.getCustomData().values().stream()
                .anyMatch(v -> v != null && v.toString().toLowerCase().contains(needle));
    }

    // full = false hides phone numbers (what staff are allowed to see)
    private List<AppointmentResponse> respond(List<Appointment> list, boolean full) {
        Set<Long> customerIds = new HashSet<>();
        Set<Long> leadIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (Appointment a : list) {
            if (a.getCustomerId() != null) customerIds.add(a.getCustomerId());
            if (a.getLeadId() != null) leadIds.add(a.getLeadId());
            if (a.getAssignedUserId() != null) userIds.add(a.getAssignedUserId());
        }
        Map<Long, Customer> customers = customerIds.isEmpty() ? Map.of()
                : customerRepository.findAllById(customerIds).stream()
                        .collect(Collectors.toMap(Customer::getId, c -> c, (x, y) -> x));
        Map<Long, String> leads = leadIds.isEmpty() ? Map.of()
                : leadRepository.findAllById(leadIds).stream()
                        .collect(Collectors.toMap(Lead::getId, Lead::getFullName, (x, y) -> x));
        Map<Long, String> users = userIds.isEmpty() ? Map.of()
                : userRepository.findAllById(userIds).stream()
                        .collect(Collectors.toMap(AppUser::getId, AppUser::getFullName, (x, y) -> x));
        LocalDateTime now = now();

        return list.stream().map(a -> {
            Customer c = customers.get(a.getCustomerId());
            return new AppointmentResponse(a.getId(), a.getTitle(), a.getType(),
                    a.getStartsAt(), a.getStartsAt().plusMinutes(a.getDurationMin()), a.getDurationMin(),
                    a.getStatus(),
                    a.getCustomerId(), c == null ? null : c.getFullName(),
                    full && c != null ? c.getPhone() : null,
                    a.getLeadId(), leads.get(a.getLeadId()),
                    a.getAssignedUserId(), users.get(a.getAssignedUserId()),
                    a.getLocation(), a.getNotes(), needsOutcome(a, now),
                    a.getCustomData(), a.getCreatedAt(), a.getUpdatedAt());
        }).toList();
    }
}