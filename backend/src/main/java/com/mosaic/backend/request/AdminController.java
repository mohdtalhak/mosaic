package com.mosaic.backend.request;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private static final Set<String> STATUSES = Set.of("NEW", "IN_PROGRESS", "DONE", "REJECTED");

    private final TemplateRequestRepository repository;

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

    @PatchMapping("/template-requests/{id}/status")
    public TemplateRequest setStatus(@RequestHeader(value = "X-Admin-Key", required = false) String key,
                                     @PathVariable Long id,
                                     @RequestBody Map<String, String> body) {
        check(key);
        String status = body.getOrDefault("status", "").toUpperCase();
        if (!STATUSES.contains(status)) {
            throw new IllegalArgumentException("status must be one of " + STATUSES);
        }
        TemplateRequest r = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        r.setStatus(status);
        return repository.save(r);
    }

    private void check(String provided) {
        if (adminKey == null || adminKey.isBlank() || provided == null
                || !MessageDigest.isEqual(adminKey.getBytes(StandardCharsets.UTF_8),
                                          provided.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}