package com.mosaic.backend.dashboard;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService service;

    @GetMapping
    public DashboardResponse get(Authentication auth) {
        boolean salesperson = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SALESPERSON"));
        return service.get((Long) auth.getPrincipal(), salesperson);
    }
}