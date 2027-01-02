package com.mosaic.backend.billing;

import com.mosaic.backend.admin.AdminKeyGuard;
import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminBillingController {

    private final AdminKeyGuard guard;
    private final CompanyRepository companyRepository;
    private final BillingNotifier notifier;
    private final BillingReminderJob reminderJob;
    private final BillingService billing;

    public record DaysRequest(Integer days) {}

    @GetMapping("/companies/{id}/billing")
    public Map<String, Object> view(@RequestHeader(value = "X-Admin-Key", required = false) String key,
                                    @PathVariable Long id) {
        guard.check(key);
        return describe(find(id));
    }

    // Adds days to the trial (or to the paid time). Body: { "days": 7 }
    @PostMapping("/companies/{id}/extend")
    public Map<String, Object> extend(@RequestHeader(value = "X-Admin-Key", required = false) String key,
                                      @PathVariable Long id,
                                      @RequestBody(required = false) DaysRequest body) {
        guard.check(key);
        int days = days(body, null);
        Company c = find(id);
        Instant now = Instant.now();
        if ("ACTIVE".equals(c.getPlanStatus())) {
            if (c.getPaidUntil() == null) {
                throw new IllegalArgumentException("This company has unlimited access, nothing to extend");
            }
            Instant base = c.getPaidUntil().isAfter(now) ? c.getPaidUntil() : now;
            c.setPaidUntil(base.plus(days, ChronoUnit.DAYS));
        } else {
            Instant base = (c.getTrialEndsAt() != null && c.getTrialEndsAt().isAfter(now))
                    ? c.getTrialEndsAt() : now;
            c.setTrialEndsAt(base.plus(days, ChronoUnit.DAYS));
        }
        companyRepository.save(c);
        notifier.send(c.getId(), "Our team extended your access by " + days + " days.");
        return describe(c);
    }

    // Activates the company without Razorpay. Body optional: { "days": 30 }
    @PostMapping("/companies/{id}/mark-paid")
    public Map<String, Object> markPaid(@RequestHeader(value = "X-Admin-Key", required = false) String key,
                                        @PathVariable Long id,
                                        @RequestBody(required = false) DaysRequest body) {
        guard.check(key);
        int days = days(body, BillingService.PLAN_DAYS);
        Company c = find(id);
        Instant now = Instant.now();
        Instant base = now;
        if (c.getPaidUntil() != null && c.getPaidUntil().isAfter(base)) {
            base = c.getPaidUntil();
        }
        if ("TRIAL".equals(c.getPlanStatus()) && c.getTrialEndsAt() != null && c.getTrialEndsAt().isAfter(base)) {
            base = c.getTrialEndsAt();
        }
        c.setPlanStatus("ACTIVE");
        c.setPaidUntil(base.plus(days, ChronoUnit.DAYS));
        companyRepository.save(c);
        notifier.send(c.getId(), "Your plan was activated by our team for " + days + " days.");
        return describe(c);
    }

    // For testing: runs the daily reminder job right now
    @PostMapping("/billing/run-reminders")
    public Map<String, Object> runReminders(
            @RequestHeader(value = "X-Admin-Key", required = false) String key) {
        guard.check(key);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sent", reminderJob.run());
        out.put("ranAt", Instant.now());
        return out;
    }

    private Company find(Long id) {
        return companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
    }

    private static int days(DaysRequest body, Integer fallback) {
        Integer d = body == null ? null : body.days();
        if (d == null) {
            d = fallback;
        }
        if (d == null || d < 1 || d > 365) {
            throw new IllegalArgumentException("days must be between 1 and 365");
        }
        return d;
    }

    private Map<String, Object> describe(Company c) {
        Instant now = Instant.now();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("name", c.getName());
        m.put("planStatus", c.getPlanStatus());
        m.put("effectiveStatus", BillingService.effectiveStatus(c, now));
        m.put("trialEndsAt", c.getTrialEndsAt());
        m.put("paidUntil", c.getPaidUntil());
        m.put("daysLeft", BillingService.daysLeft(c, now));
        m.put("priceMonthly", billing.priceOf(c));
        m.put("currency", "INR");
        m.put("blocked", BillingService.isBlocked(c));
        return m;
    }
}