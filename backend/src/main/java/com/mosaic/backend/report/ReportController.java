package com.mosaic.backend.report;

import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.insights.AiRateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.regex.Pattern;

/** Daily report settings. OWNER only (set in SecurityConfig). */
@Slf4j
@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class ReportController {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    public record SettingBody(Boolean enabled, String email) {
    }

    public record SettingResponse(boolean enabled, String email) {
    }

    private final ReportSettingStore store;
    private final DailyReportService reports;
    private final AiRateLimiter limiter;

    @GetMapping("/settings")
    public SettingResponse get() {
        ReportSettingStore.Setting s = store.get(TenantContext.get());
        return new SettingResponse(s.enabled(), s.sendTo());
    }

    @PutMapping("/settings")
    public SettingResponse save(@RequestBody SettingBody body) {
        boolean enabled = body != null && Boolean.TRUE.equals(body.enabled());
        String email = body == null || body.email() == null ? null : body.email().trim();
        if (email != null && email.isEmpty()) {
            email = null;
        }
        if (email != null && (email.length() > 200 || !EMAIL.matcher(email).matches())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That email address does not look right.");
        }
        if (enabled && email == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please give an email address for the report.");
        }
        store.save(TenantContext.get(), enabled, email);
        return new SettingResponse(enabled, email);
    }

    /** Sends today's report right now to the saved address (handy for testing and for the demo). */
    @PostMapping("/send-now")
    public Map<String, Object> sendNow() {
        Long companyId = TenantContext.get();
        ReportSettingStore.Setting s = store.get(companyId);
        if (s.sendTo() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Save an email address first.");
        }
        limiter.check("report", companyId, 3, "You already sent a few reports this hour. Please try again later.");
        try {
            boolean sent = reports.send(companyId, s.sendTo());
            return sent
                    ? Map.of("sent", true, "to", s.sendTo())
                    : Map.of("sent", false, "note", "Email is switched off on this server, so nothing was sent.");
        } catch (RuntimeException e) {
            log.warn("send-now failed: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Could not send the report email.");
        }
    }
}