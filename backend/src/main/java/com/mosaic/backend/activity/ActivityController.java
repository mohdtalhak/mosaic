package com.mosaic.backend.activity;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ActivityController {

    private final ActivityService service;

    @GetMapping("/leads/{id}/activities")
    public List<ActivityResponse> leadTimeline(@PathVariable Long id) {
        return service.listForLead(id);
    }

    @PostMapping("/leads/{id}/activities")
    @ResponseStatus(HttpStatus.CREATED)
    public ActivityResponse addToLead(@PathVariable Long id, @Valid @RequestBody ActivityRequest req) {
        return service.addToLead(id, req);
    }

    @GetMapping("/customers/{id}/activities")
    public List<ActivityResponse> customerTimeline(@PathVariable Long id) {
        return service.listForCustomer(id);
    }

    @PostMapping("/customers/{id}/activities")
    @ResponseStatus(HttpStatus.CREATED)
    public ActivityResponse addToCustomer(@PathVariable Long id, @Valid @RequestBody ActivityRequest req) {
        return service.addToCustomer(id, req);
    }

    @DeleteMapping("/activities/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication auth) {
        boolean moderator = auth.getAuthorities().stream().anyMatch(a ->
                a.getAuthority().equals("ROLE_OWNER") || a.getAuthority().equals("ROLE_MANAGER"));
        service.delete(id, (Long) auth.getPrincipal(), moderator);
    }
}