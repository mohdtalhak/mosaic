package com.mosaic.backend.request;

import com.mosaic.backend.mail.MailService;
import com.mosaic.backend.notification.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private static final Set<String> STATUSES = Set.of("NEW", "IN_PROGRESS", "DONE", "REJECTED");

    private final TemplateRequestRepository repository;
    private final NotificationService notificationService;
    private final MailService mailService;

    @Value("${mosaic.admin.key:}")
    private String adminKey;

    @GetMapping("/template-requests")
    public List<TemplateRequest> list(@RequestHeader(value = "X-Admin-Key", required = false) String key,
                                      @RequestParam(required = false) String status) {
        check(key);
        return (status == null || status.isBlank())
                ? repository.findAllByOrderByCreatedAtDesc()
                : repository.findByStatusOrderByCreatedAtDesc(status.toUpperCase());
    }

    // body: { "status": "DONE", "reply": "optional message the client will see" }
    @PatchMapping("/template-requests/{id}/status")
    public TemplateRequest setStatus(@RequestHeader(value = "X-Admin-Key", required = false) String key,
                                     @PathVariable Long id,
                                     @RequestBody Map<String, String> body) {
        check(key);
        String status = body.getOrDefault("status", "").toUpperCase();
        if (!STATUSES.contains(status)) {
            throw new IllegalArgumentException("status must be one of " + STATUSES);
        }
        String reply = body.get("reply");
        if (reply != null && reply.length() > 1000) {
            throw new IllegalArgumentException("reply is too long (max 1000 characters)");
        }
        TemplateRequest r = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        r.setStatus(status);
        if (reply != null && !reply.isBlank()) {
            r.setAdminReply(reply.trim());
        }
        r.setUpdatedAt(Instant.now());
        TemplateRequest saved = repository.save(r);

        if (!"NEW".equals(status)) {
            // Registered companies also get an in-app notification
            if (saved.getCompanyId() != null) {
                String msg = "Your request (" + saved.getBusinessType() + ") is now "
                        + status.replace('_', ' ').toLowerCase() + "."
                        + (saved.getAdminReply() != null ? " " + saved.getAdminReply() : "");
                notificationService.create(saved.getCompanyId(), msg);
            }
            // Everyone gets the email, visitors have no other way to hear from us
            mailService.requestUpdated(saved);
        }
        return saved;
    }

    private void check(String provided) {
        if (adminKey == null || adminKey.isBlank() || provided == null
                || !MessageDigest.isEqual(adminKey.getBytes(StandardCharsets.UTF_8),
                                          provided.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}