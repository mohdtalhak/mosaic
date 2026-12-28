package com.mosaic.backend.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService service;

    @GetMapping
    public List<Notification> list() { return service.latest(); }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount() { return Map.of("count", service.unreadCount()); }

    @PatchMapping("/{id}/read")
    public Notification markRead(@PathVariable Long id) { return service.markRead(id); }

    @PostMapping("/read-all")
    public Map<String, String> readAll() {
        service.markAllRead();
        return Map.of("message", "All marked as read");
    }
}