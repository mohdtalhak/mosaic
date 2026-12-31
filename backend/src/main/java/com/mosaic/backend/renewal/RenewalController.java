package com.mosaic.backend.renewal;

import com.mosaic.backend.renewal.RenewalDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/renewals")
@RequiredArgsConstructor
public class RenewalController {

    private final RenewalService service;

    @GetMapping("/types")
    public List<String> types() {
        return service.types();
    }

    @GetMapping("/summary")
    public RenewalSummary summary() {
        return service.summary();
    }

    // ?status=OPEN&overdue=true&dueWithinDays=30&mine=true&q=insurance
    @GetMapping
    public List<RenewalResponse> list(@RequestParam(required = false) RenewalStatus status,
                                      @RequestParam(defaultValue = "false") boolean overdue,
                                      @RequestParam(required = false) Integer dueWithinDays,
                                      @RequestParam(required = false) Long customerId,
                                      @RequestParam(required = false) Long assignedUserId,
                                      @RequestParam(defaultValue = "false") boolean mine,
                                      @RequestParam(required = false) String q,
                                      Authentication auth) {
        return service.list(status, overdue, dueWithinDays, customerId, assignedUserId, mine, q, userId(auth));
    }

    @GetMapping("/{id}")
    public RenewalResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RenewalResponse create(@Valid @RequestBody RenewalRequest req, Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER", "ROLE_SALESPERSON");
        return service.create(req, userId(auth));
    }

    @PutMapping("/{id}")
    public RenewalResponse update(@PathVariable Long id, @Valid @RequestBody RenewalRequest req,
                                  Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER", "ROLE_SALESPERSON");
        return service.update(id, req);
    }

    @PatchMapping("/{id}/done")
    public DoneResult done(@PathVariable Long id, Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER", "ROLE_SALESPERSON");
        return service.markDone(id, userId(auth));
    }

    @PatchMapping("/{id}/dismiss")
    public RenewalResponse dismiss(@PathVariable Long id, Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER", "ROLE_SALESPERSON");
        return service.dismiss(id);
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

    private void requireAny(Authentication auth, String... roles) {
        Set<String> allowed = Set.of(roles);
        if (auth.getAuthorities().stream().noneMatch(a -> allowed.contains(a.getAuthority()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your role cannot do this");
        }
    }
}