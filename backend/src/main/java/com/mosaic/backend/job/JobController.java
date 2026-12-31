package com.mosaic.backend.job;

import com.mosaic.backend.job.JobDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
public class JobController {

    private final JobService service;

    @GetMapping("/statuses")
    public List<StatusResponse> statuses() {
        return service.statuses();
    }

    @GetMapping("/summary")
    public JobSummary summary(Authentication auth) {
        return service.summary(userId(auth), isStaff(auth));
    }

    @GetMapping
    public List<JobResponse> list(@RequestParam(required = false) Long statusId,
                                  @RequestParam(required = false) Long assignedUserId,
                                  @RequestParam(required = false) Long customerId,
                                  @RequestParam(defaultValue = "false") boolean mine,
                                  @RequestParam(defaultValue = "false") boolean overdue,
                                  @RequestParam(required = false) String q,
                                  Authentication auth) {
        return service.list(statusId, assignedUserId, customerId, mine, overdue, q, userId(auth), isStaff(auth));
    }

    @GetMapping("/{id}")
    public JobDetail get(@PathVariable Long id, Authentication auth) {
        return service.get(id, userId(auth), isStaff(auth));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JobDetail create(@Valid @RequestBody JobRequest req, Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER", "ROLE_SALESPERSON");
        return service.create(req, userId(auth));
    }

    @PutMapping("/{id}")
    public JobDetail update(@PathVariable Long id, @Valid @RequestBody JobRequest req, Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER", "ROLE_SALESPERSON");
        return service.update(id, req, userId(auth));
    }

    @PatchMapping("/{id}/status")
    public JobDetail status(@PathVariable Long id, @Valid @RequestBody StatusRequest req, Authentication auth) {
        return service.changeStatus(id, req.statusId(), userId(auth), isStaff(auth));
    }

    @PatchMapping("/{id}/assign")
    public JobDetail assign(@PathVariable Long id, @RequestBody AssignRequest req, Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER", "ROLE_SALESPERSON");
        return service.assign(id, req.userId(), userId(auth));
    }

    @PostMapping("/{id}/notes")
    public JobDetail addNote(@PathVariable Long id, @Valid @RequestBody NoteRequest req, Authentication auth) {
        return service.addNote(id, req.content(), userId(auth), isStaff(auth));
    }

    @PostMapping("/{id}/parts")
    public JobDetail addPart(@PathVariable Long id, @Valid @RequestBody PartRequest req, Authentication auth) {
        return service.addPart(id, req, userId(auth), isStaff(auth));
    }

    @DeleteMapping("/{id}/parts/{partId}")
    public JobDetail removePart(@PathVariable Long id, @PathVariable Long partId, Authentication auth) {
        return service.removePart(id, partId, userId(auth), isStaff(auth));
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