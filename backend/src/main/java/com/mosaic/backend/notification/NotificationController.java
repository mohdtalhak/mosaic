package com.mosaic.backend.notification;

import com.mosaic.backend.common.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService service;
    private final AlertScheduler alerts;

    // The latest 50 for the logged-in person. Add ?unread=true for unread ones only.
    @GetMapping
    public List<NotificationResponse> list(@RequestParam(defaultValue = "false") boolean unread,
                                           Authentication auth) {
        return service.list(userId(auth), unread);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(Authentication auth) {
        return Map.of("count", service.unreadCount(userId(auth)));
    }

    @PatchMapping("/{id}/read")
    public NotificationResponse markRead(@PathVariable Long id, Authentication auth) {
        return service.markRead(id, userId(auth));
    }

    @PostMapping("/read-all")
    public Map<String, String> readAll(Authentication auth) {
        service.markAllRead(userId(auth));
        return Map.of("message", "All marked as read");
    }

    // Runs today's 8:05 checks for the owner's own workspace right now (handy for testing and the demo).
    // Safe to press again: the same alert is never created twice in a day.
    @PostMapping("/run-alerts")
    public Map<String, String> runAlerts(Authentication auth) {
        boolean owner = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_OWNER"));
        if (!owner) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner can do this");
        }
        alerts.runForCompany(TenantContext.get());
        return Map.of("status", "done");
    }

    private Long userId(Authentication auth) {
        return (Long) auth.getPrincipal();
    }
}