package com.mosaic.backend.task;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService service;

    @GetMapping
    public List<TaskResponse> list(@RequestParam(required = false) TaskStatus status,
                                   @RequestParam(required = false) Long assignedUserId,
                                   @RequestParam(required = false) Long leadId,
                                   @RequestParam(required = false) Long customerId,
                                   @RequestParam(defaultValue = "false") boolean mine,
                                   Authentication auth) {
        return service.list(status, assignedUserId, leadId, customerId, mine, userId(auth), isRestricted(auth));
    }

    @GetMapping("/{id}")
    public TaskResponse get(@PathVariable Long id, Authentication auth) {
        return service.get(id, userId(auth), isRestricted(auth));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@Valid @RequestBody TaskRequest req, Authentication auth) {
        return service.create(req, userId(auth), isRestricted(auth));
    }

    @PutMapping("/{id}")
    public TaskResponse update(@PathVariable Long id, @Valid @RequestBody TaskRequest req, Authentication auth) {
        return service.update(id, req, userId(auth), isRestricted(auth));
    }

    @PatchMapping("/{id}/status")
    public TaskResponse setStatus(@PathVariable Long id, @Valid @RequestBody TaskStatusRequest req,
                                  Authentication auth) {
        return service.setStatus(id, req.status(), userId(auth), isRestricted(auth));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication auth) {
        service.delete(id, userId(auth), isRestricted(auth));
    }

    private Long userId(Authentication auth) {
        return (Long) auth.getPrincipal();
    }

    // Salespeople and staff only ever see and handle their own tasks
    private boolean isRestricted(Authentication auth) {
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SALESPERSON")
                        || a.getAuthority().equals("ROLE_STAFF"));
    }
}