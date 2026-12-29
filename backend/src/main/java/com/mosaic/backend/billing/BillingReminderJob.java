package com.mosaic.backend.billing;

import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class BillingReminderJob {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy").withZone(IST);
    private static final int WARN_DAYS = 3;       // warn this many days before the end
    private static final int ENDED_DAYS = 7;      // tell about an ended plan for this many days

    private final CompanyRepository companyRepository;
    private final BillingNotifier notifier;

    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Kolkata")
    public void daily() {
        log.info("Billing reminders sent: {}", run());
    }

    // Each message contains the end date, so one company gets each message only once per period.
    public int run() {
        Instant now = Instant.now();
        int sent = 0;
        for (Company c : companyRepository.findAll()) {
            boolean paid = "ACTIVE".equals(c.getPlanStatus());
            Instant end = paid ? c.getPaidUntil() : c.getTrialEndsAt();
            if (end == null) {
                continue;                              // unlimited legacy company
            }
            String what = paid ? "plan" : "free trial";
            if (end.isAfter(now)) {
                if (end.isBefore(now.plus(WARN_DAYS, ChronoUnit.DAYS))) {
                    String msg = "Your " + what + " ends on " + DAY.format(end)
                            + ". Pay to keep your workspace running.";
                    if (notifier.sendOnce(c.getId(), msg)) {
                        sent++;
                    }
                }
            } else if (end.isAfter(now.minus(ENDED_DAYS, ChronoUnit.DAYS))) {
                String msg = "Your " + what + " ended on " + DAY.format(end)
                        + ". Pay to continue using your workspace.";
                if (notifier.sendOnce(c.getId(), msg)) {
                    sent++;
                }
            }
        }
        return sent;
    }
}