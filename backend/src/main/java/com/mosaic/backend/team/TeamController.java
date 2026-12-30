package com.mosaic.backend.team;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/team")
@RequiredArgsConstructor
public class TeamController {

    private final TeamService service;

    @GetMapping
    public List<TeamMemberResponse> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TeamMemberResponse create(@Valid @RequestBody TeamMemberRequest req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public TeamMemberResponse update(@PathVariable Long id,
                                     @Valid @RequestBody UpdateTeamMemberRequest req) {
        return service.update(id, req);
    }

    @PatchMapping("/{id}/active")
    public TeamMemberResponse setActive(@PathVariable Long id,
                                        @Valid @RequestBody ActiveRequest req,
                                        Authentication authentication) {
        return service.setActive(id, req.active(), (Long) authentication.getPrincipal());
    }

    @PostMapping("/{id}/resend-invite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resendInvite(@PathVariable Long id) {
        service.resendInvite(id);
    }
}