package com.mosaic.backend.notification;

import com.mosaic.backend.workspace.WorkspaceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/**
 * The morning check (8:05): tasks due, jobs overdue, payments overdue. Every alert has a date in its
 * dedupe key, so running it twice on the same day creates nothing new.
 * Also tidies up old notifications at night.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertScheduler {

    private final JdbcTemplate jdbc;
    private final NotificationService notifications;
    private final WorkspaceService workspaceService;

    @Value("${mosaic.timezone:Asia/Kolkata}")
    private String timezone;

    @Scheduled(cron = "0 5 8 * * *", zone = "${mosaic.timezone:Asia/Kolkata}")
    public void morningAlerts() {
        List<Long> companies = jdbc.queryForList("select id from company", Long.class);
        for (Long companyId : companies) {
            try {
                runForCompany(companyId);
            } catch (Exception e) {
                log.error("Morning alerts failed for company {}: {}", companyId, e.getMessage());
            }
        }
    }

    // Read notifications older than 30 days and anything older than 90 days
    @Scheduled(cron = "0 30 3 * * *", zone = "${mosaic.timezone:Asia/Kolkata}")
    public void cleanup() {
        int removed = jdbc.update("delete from notification where created_at < now() - interval '90 days' "
                + "or (is_read and created_at < now() - interval '30 days')");
        if (removed > 0) {
            log.info("Removed {} old notifications", removed);
        }
    }

    public void runForCompany(Long companyId) {
        LocalDate today = LocalDate.now(ZoneId.of(timezone));

        if (workspaceService.isEnabled(companyId, "TASKS")) {
            tasks(companyId, today);
        }
        if (workspaceService.isEnabled(companyId, "JOBS")) {
            jobs(companyId, today);
        }
        if (workspaceService.isEnabled(companyId, "PAYMENTS")) {
            payments(companyId, today);
        }
    }

    // One short message per person: "3 due today, 1 overdue"
    private void tasks(Long companyId, LocalDate today) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select assigned_user_id, "
                        + "count(*) filter (where due_date = ?) as due_today, "
                        + "count(*) filter (where due_date < ?) as overdue "
                        + "from task where company_id = ? and status = 'OPEN' "
                        + "and assigned_user_id is not null and due_date <= ? group by assigned_user_id",
                today, today, companyId, today);
        for (Map<String, Object> r : rows) {
            long dueToday = ((Number) r.get("due_today")).longValue();
            long overdue = ((Number) r.get("overdue")).longValue();
            if (dueToday + overdue == 0) {
                continue;
            }
            String body = (dueToday > 0 ? dueToday + " due today" : "")
                    + (dueToday > 0 && overdue > 0 ? ", " : "")
                    + (overdue > 0 ? overdue + " overdue" : "");
            notifications.toUser(companyId, ((Number) r.get("assigned_user_id")).longValue(),
                    "TASKS_DIGEST", "Your tasks for today", body, "TASKS", null, "tasks-" + today);
        }
    }

    private void jobs(Long companyId, LocalDate today) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select j.assigned_user_id, count(*) as n from job j "
                        + "join job_status s on s.id = j.status_id "
                        + "where j.company_id = ? and s.kind = 'OPEN' and j.due_date < ? "
                        + "group by j.assigned_user_id",
                companyId, today);
        long total = 0;
        for (Map<String, Object> r : rows) {
            long n = ((Number) r.get("n")).longValue();
            total += n;
            if (r.get("assigned_user_id") != null) {
                notifications.toUser(companyId, ((Number) r.get("assigned_user_id")).longValue(),
                        "JOBS_OVERDUE", n + (n == 1 ? " of your jobs is overdue" : " of your jobs are overdue"),
                        null, "JOBS", null, "jobs-overdue-me-" + today);
            }
        }
        if (total > 0) {
            notifications.toManagers(companyId, null, "JOBS_OVERDUE",
                    total + (total == 1 ? " job is overdue" : " jobs are overdue"),
                    "Open the jobs list and filter by overdue", "JOBS", null, "jobs-overdue-" + today);
        }
    }

    private void payments(Long companyId, LocalDate today) {
        Map<String, Object> r = jdbc.queryForMap(
                "select count(*) as n, coalesce(sum(amount), 0) as total from payment "
                        + "where company_id = ? and status = 'PENDING' and due_date < ?",
                companyId, today);
        long n = ((Number) r.get("n")).longValue();
        if (n > 0) {
            BigDecimal total = new BigDecimal(String.valueOf(r.get("total")));
            notifications.toManagers(companyId, null, "PAYMENTS_OVERDUE",
                    n + (n == 1 ? " payment is overdue" : " payments are overdue"),
                    "Total " + total.stripTrailingZeros().toPlainString(), "PAYMENTS", null,
                    "payments-overdue-" + today);
        }
    }
}