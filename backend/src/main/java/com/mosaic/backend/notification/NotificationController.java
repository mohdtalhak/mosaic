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

    // Deletes the person's already-read notifications
    @DeleteMapping("/read")
    public Map<String, Object> clearRead(Authentication auth) {
        return Map.of("deleted", service.clearRead(userId(auth)));
    }

    // Deletes all of the person's notifications
    @DeleteMapping
    public Map<String, Object> clearAll(Authentication auth) {
        return Map.of("deleted", service.clearAll(userId(auth)));
    }

    // Deletes one of the person's own notifications
    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id, Authentication auth) {
        service.delete(id, userId(auth));
        return Map.of("message", "Deleted");
    }

    // Runs today's 8:05 checks for the workspace right now (handy for testing and the demo).
    // Owners and managers may press it. Safe to press again: the same alert is never created twice in a day.
    @PostMapping("/run-alerts")
    public Map<String, String> runAlerts(Authentication auth) {
        boolean allowed = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_OWNER") || a.getAuthority().equals("ROLE_MANAGER"));
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner or a manager can do this");
        }
        alerts.runForCompany(TenantContext.get());
        return Map.of("status", "done");
    }

    private Long userId(Authentication auth) {
        return (Long) auth.getPrincipal();
    }
}