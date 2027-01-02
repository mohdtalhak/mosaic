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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Report settings. OWNER and MANAGER (set in SecurityConfig). */
@Slf4j
@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class ReportController {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final int MAX_RECIPIENTS = 5;

    /** Anything left out (null) keeps its current value. Send emails as a list, or email as one text (commas allowed). */
    public record SettingBody(Boolean enabled, String email, List<String> emails, String frequency,
                              Boolean includeNumbers, Boolean includeInsights, Boolean includeAttachments) {
    }

    /** email = all addresses joined by commas (kept for the older frontend). lastSentOn = null means never. */
    public record SettingResponse(boolean enabled, String email, List<String> emails, String frequency,
                                  boolean includeNumbers, boolean includeInsights, boolean includeAttachments,
                                  LocalDate lastSentOn) {
        static SettingResponse from(ReportSettingStore.Setting s) {
            return new SettingResponse(s.enabled(), s.sendTo(), s.emails(), s.frequency(),
                    s.includeNumbers(), s.includeInsights(), s.includeAttachments(), s.lastSentOn());
        }
    }

    private final ReportSettingStore store;
    private final DailyReportService reports;
    private final AiRateLimiter limiter;

    @GetMapping("/settings")
    public SettingResponse get() {
        return SettingResponse.from(store.get(TenantContext.get()));
    }

    @PutMapping("/settings")
    public SettingResponse save(@RequestBody SettingBody body) {
        Long companyId = TenantContext.get();
        ReportSettingStore.Setting cur = store.get(companyId);

        boolean enabled = body != null && Boolean.TRUE.equals(body.enabled());

        List<String> emails = cur.emails();
        if (body != null && (body.emails() != null || body.email() != null)) {
            emails = parseEmails(body.emails(), body.email());
        }

        String frequency = cur.frequency();
        if (body != null && body.frequency() != null) {
            frequency = body.frequency().trim().toUpperCase();
            if (!frequency.equals("DAILY") && !frequency.equals("WEEKLY")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Frequency must be DAILY or WEEKLY.");
            }
        }

        boolean numbers = body != null && body.includeNumbers() != null ? body.includeNumbers() : cur.includeNumbers();
        boolean insights = body != null && body.includeInsights() != null ? body.includeInsights() : cur.includeInsights();
        boolean attachments = body != null && body.includeAttachments() != null
                ? body.includeAttachments() : cur.includeAttachments();
        if (!numbers && !insights && !attachments) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pick at least one thing to include in the report.");
        }
        if (enabled && emails.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please give an email address for the report.");
        }

        String sendTo = emails.isEmpty() ? null : String.join(",", emails);
        store.save(companyId, enabled, sendTo, frequency, numbers, insights, attachments);
        return SettingResponse.from(store.get(companyId));
    }

    /** Sends the report right now to the saved addresses (handy for testing and for the demo). */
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

    // Takes the list and/or the comma-separated text, checks each address, removes repeats
    private static List<String> parseEmails(List<String> list, String text) {
        List<String> raw = new ArrayList<>();
        if (list != null) {
            raw.addAll(list);
        }
        if (text != null) {
            for (String part : text.split("[,;\\s]+")) {
                raw.add(part);
            }
        }
        Set<String> out = new LinkedHashSet<>();
        for (String r : raw) {
            if (r == null || r.trim().isEmpty()) {
                continue;
            }
            String e = r.trim().toLowerCase();
            if (e.length() > 150 || !EMAIL.matcher(e).matches()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "\"" + r.trim() + "\" does not look like an email address.");
            }
            out.add(e);
        }
        if (out.size() > MAX_RECIPIENTS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can add up to " + MAX_RECIPIENTS + " email addresses.");
        }
        return new ArrayList<>(out);
    }
}