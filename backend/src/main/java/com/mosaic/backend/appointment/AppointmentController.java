package com.mosaic.backend.appointment;

import com.mosaic.backend.appointment.AppointmentDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/appointments")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService service;

    @GetMapping("/types")
    public List<String> types() {
        return service.types();
    }

    @GetMapping("/summary")
    public AppointmentSummary summary(Authentication auth) {
        return service.summary(userId(auth), isStaff(auth));
    }

    @GetMapping("/today")
    public List<AppointmentResponse> today(Authentication auth) {
        return service.today(userId(auth), isStaff(auth));
    }

    // Dates are inclusive, like ?from=2027-01-05&to=2027-01-11. Sorted by start time.
    @GetMapping
    public List<AppointmentResponse> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) Long assignedUserId,
            @RequestParam(required = false) Long customerId,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(required = false) String q,
            Authentication auth) {
        return service.list(from, to, status, assignedUserId, customerId, mine, q, userId(auth), isStaff(auth));
    }

    @GetMapping("/{id}")
    public AppointmentResponse get(@PathVariable Long id, Authentication auth) {
        return service.get(id, userId(auth), isStaff(auth));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse create(@Valid @RequestBody AppointmentRequest req,
                                      @RequestParam(defaultValue = "false") boolean force,
                                      Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER", "ROLE_SALESPERSON");
        return service.create(req, userId(auth), force);
    }

    @PutMapping("/{id}")
    public AppointmentResponse update(@PathVariable Long id, @Valid @RequestBody AppointmentRequest req,
                                      @RequestParam(defaultValue = "false") boolean force,
                                      Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER", "ROLE_SALESPERSON");
        return service.update(id, req, userId(auth), force);
    }

    // Staff can mark their own appointments done, cancelled or no-show
    @PatchMapping("/{id}/status")
    public AppointmentResponse status(@PathVariable Long id, @Valid @RequestBody StatusRequest req,
                                      Authentication auth) {
        return service.changeStatus(id, req.status(), userId(auth), isStaff(auth));
    }

    @PatchMapping("/{id}/reschedule")
    public AppointmentResponse reschedule(@PathVariable Long id, @Valid @RequestBody RescheduleRequest req,
                                          @RequestParam(defaultValue = "false") boolean force,
                                          Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER", "ROLE_SALESPERSON");
        return service.reschedule(id, req, userId(auth), force);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER");
        service.delete(id);
    }

    private Long userId(Authentication auth) {
        return (Long) auth.getPrincipal();
    }

    private boolean isStaff(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"));
    }

    private void requireAny(Authentication auth, String... roles) {
        Set<String> allowed = Set.of(roles);
        if (auth.getAuthorities().stream().noneMatch(a -> allowed.contains(a.getAuthority()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your role cannot do this");
        }
    }
}