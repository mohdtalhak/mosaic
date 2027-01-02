package com.mosaic.backend.report;

import com.mosaic.backend.export.ExportService;
import com.mosaic.backend.insights.AiDtos.Insight;
import com.mosaic.backend.insights.AiDtos.InsightsResponse;
import com.mosaic.backend.insights.BusinessSnapshot;
import com.mosaic.backend.insights.InsightsService;
import com.mosaic.backend.insights.SnapshotService;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The 8 AM email: key numbers, an AI-written summary (if the AI is on) and the data as CSV attachments.
 * Only companies that switched it on (PUT /api/report/settings) get one. Each company chooses DAILY or WEEKLY
 * (Mondays), up to 5 addresses, and which parts go in the email.
 */
@Slf4j
@Service
public class DailyReportService {

    private static final DateTimeFormatter NICE_DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final ReportSettingStore store;
    private final SnapshotService snapshots;
    private final InsightsService insights;
    private final ExportService exports;
    private final JavaMailSender mailSender;
    private final boolean mailEnabled;
    private final String from;
    private final String siteUrl;

    public DailyReportService(ReportSettingStore store, SnapshotService snapshots, InsightsService insights,
                              ExportService exports, JavaMailSender mailSender,
                              @Value("${mosaic.mail.enabled:false}") boolean mailEnabled,
                              @Value("${spring.mail.username:}") String from,
                              @Value("${mosaic.mail.site-url:}") String siteUrl) {
        this.store = store;
        this.snapshots = snapshots;
        this.insights = insights;
        this.exports = exports;
        this.mailSender = mailSender;
        this.mailEnabled = mailEnabled;
        this.from = from;
        this.siteUrl = siteUrl;
    }

    @Scheduled(cron = "0 0 8 * * *", zone = "${mosaic.timezone:Asia/Kolkata}")
    public void runDaily() {
        LocalDate today = LocalDate.now();
        List<ReportSettingStore.Due> due = store.due(today);
        log.info("Report: {} compan{} due", due.size(), due.size() == 1 ? "y" : "ies");
        for (ReportSettingStore.Due d : due) {
            try {
                if (send(d.companyId(), d.sendTo())) {
                    store.markSent(d.companyId(), today);
                }
            } catch (RuntimeException e) {
                log.warn("Report for company {} failed: {}", d.companyId(), e.getMessage());
            }
        }
    }

    /**
     * "to" may hold several addresses separated by commas.
     * Returns true if an email was really sent, false if mail is switched off. Throws if sending fails.
     */
    public boolean send(Long companyId, String to) {
        if (!mailEnabled) {
            log.info("Report for company {} not sent: mosaic.mail.enabled is false", companyId);
            return false;
        }
        if (from == null || from.isBlank()) {
            throw new IllegalStateException("spring.mail.username is not set");
        }
        String[] recipients = Arrays.stream(to.split(",")).map(String::trim)
                .filter(s -> !s.isEmpty()).toArray(String[]::new);
        if (recipients.length == 0) {
            throw new IllegalStateException("No email address to send the report to");
        }

        ReportSettingStore.Setting opt = store.get(companyId);
        BusinessSnapshot snap = snapshots.build(companyId, false);
        InsightsResponse ai = opt.includeInsights() ? insights.generateQuietly(companyId) : null;
        String date = LocalDate.now().format(NICE_DATE);
        String kind = "WEEKLY".equals(opt.frequency()) ? "weekly" : "daily";
        String subject = "Your Mosaic " + kind + " report - " + date;
        try {
            MimeMessage msg = mailSender.createMimeMessage();
            MimeMessageHelper h = new MimeMessageHelper(msg, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED, "UTF-8");
            h.setFrom(from, "Mosaic Team");
            h.setTo(recipients);
            h.setSubject(subject);
            boolean banner = new ClassPathResource("mail/banner.png").exists();
            h.setText(plain(snap, ai, date, opt), html(snap, ai, date, banner, opt));
            if (banner) {
                h.addInline("banner", new ClassPathResource("mail/banner.png"));
            }
            if (opt.includeAttachments()) {
                String day = LocalDate.now().toString();
                attach(h, "mosaic-tasks-" + day + ".csv", exports.tasksCsv(companyId));
                if (snap.modules().contains("LEADS")) {
                    attach(h, "mosaic-leads-" + day + ".csv", exports.leadsCsv(companyId));
                }
                if (snap.modules().contains("CUSTOMERS")) {
                    attach(h, "mosaic-customers-" + day + ".csv", exports.customersCsv(companyId));
                }
            }
            mailSender.send(msg);
            log.info("Report sent for company {} to {} address(es)", companyId, recipients.length);
            return true;
        } catch (Exception e) {
            throw new IllegalStateException("Could not send the report email: " + e.getMessage(), e);
        }
    }

    private static void attach(MimeMessageHelper h, String name, byte[] bytes) throws Exception {
        h.addAttachment(name, new ByteArrayResource(bytes), "text/csv");
    }

    // ------------------------------------------------------------------ email text

    private static String plain(BusinessSnapshot s, InsightsResponse ai, String date, ReportSettingStore.Setting opt) {
        StringBuilder b = new StringBuilder();
        b.append("Good morning!\n\nHere is how ").append(s.businessName()).append(" looks on ").append(date).append(".\n\n");
        if (ai != null && !ai.headline().isEmpty()) {
            b.append(ai.headline()).append("\n\n");
            for (Insight i : ai.insights()) {
                b.append("- ").append(i.title()).append(": ").append(i.detail()).append('\n');
            }
            if (!ai.doubts().isEmpty()) {
                b.append("\nThe AI is not sure about:\n");
                ai.doubts().forEach(d -> b.append("- ").append(d).append('\n'));
            }
            b.append('\n');
        }
        if (opt.includeNumbers()) {
            for (String[] row : numbers(s)) {
                b.append(row[0]).append(": ").append(row[1]).append('\n');
            }
        }
        if (opt.includeAttachments()) {
            b.append("\nYour data is attached as CSV files (they open in Excel).\n");
        }
        b.append("\nTeam BitBusters\n");
        return b.toString();
    }

    private String html(BusinessSnapshot s, InsightsResponse ai, String date, boolean banner,
                        ReportSettingStore.Setting opt) {
        StringBuilder b = new StringBuilder();
        b.append("<div style=\"background:#ffffff;font-family:Arial,Helvetica,sans-serif;color:#2b2b2b;")
                .append("max-width:600px;margin:0 auto;font-size:15px;line-height:1.55\">");
        if (banner) {
            b.append("<img src=\"cid:banner\" alt=\"Mosaic\" style=\"width:100%;display:block;border-radius:6px\">");
        }
        b.append("<p>Good morning!</p><p>Here is how <b>").append(esc(s.businessName()))
                .append("</b> looks on ").append(esc(date)).append(".</p>");
        if (ai != null && !ai.headline().isEmpty()) {
            b.append("<p style=\"background:#fdf1ec;padding:12px 14px;border-radius:6px\">")
                    .append(esc(ai.headline())).append("</p><ul>");
            for (Insight i : ai.insights()) {
                b.append("<li><b>").append(esc(i.title())).append(".</b> ").append(esc(i.detail())).append("</li>");
            }
            b.append("</ul>");
            if (!ai.actions().isEmpty()) {
                b.append("<p><b>Try today</b></p><ul>");
                ai.actions().forEach(a -> b.append("<li>").append(esc(a)).append("</li>"));
                b.append("</ul>");
            }
            if (!ai.doubts().isEmpty()) {
                b.append("<p style=\"color:#7a6f66;font-size:13px\"><b>The AI is not sure about</b></p>")
                        .append("<ul style=\"color:#7a6f66;font-size:13px\">");
                ai.doubts().forEach(d -> b.append("<li>").append(esc(d)).append("</li>"));
                b.append("</ul>");
            }
        }
        if (opt.includeNumbers()) {
            b.append("<table style=\"border-collapse:collapse;width:100%;margin:12px 0\">");
            for (String[] row : numbers(s)) {
                b.append("<tr><td style=\"padding:6px 0;border-bottom:1px solid #eee7da\">").append(esc(row[0]))
                        .append("</td><td style=\"padding:6px 0;border-bottom:1px solid #eee7da;text-align:right\"><b>")
                        .append(esc(row[1])).append("</b></td></tr>");
            }
            b.append("</table>");
        }
        if (opt.includeAttachments()) {
            b.append("<p>Your data is attached as CSV files. They open in Excel.</p>");
        }
        if (siteUrl != null && !siteUrl.isBlank()) {
            b.append("<p><a href=\"").append(esc(siteUrl)).append("\" style=\"background:#e94b4b;color:#ffffff;")
                    .append("padding:10px 18px;border-radius:6px;text-decoration:none;display:inline-block\">")
                    .append("Open Mosaic</a></p>");
        }
        b.append("<p><b>Team BitBusters</b></p>")
                .append("<p style=\"color:#9a9088;font-size:12px\">You get this because the report is switched on for your workspace. ")
                .append("Switch it off in Mosaic any time.</p></div>");
        return b.toString();
    }

    private static List<String[]> numbers(BusinessSnapshot s) {
        java.util.ArrayList<String[]> rows = new java.util.ArrayList<>();
        if (s.modules().contains("LEADS")) {
            rows.add(new String[]{"Leads in total", String.valueOf(s.leadsTotal())});
            rows.add(new String[]{"New leads (last 7 days)", String.valueOf(s.leadsNewLast7Days())});
            rows.add(new String[]{"Leads not touched for 3 days", String.valueOf(s.leadsNotUpdated3Days())});
        }
        if (s.modules().contains("CUSTOMERS")) {
            rows.add(new String[]{"Customers", String.valueOf(s.customersTotal())});
        }
        rows.add(new String[]{"Open tasks", String.valueOf(s.tasksOpen())});
        rows.add(new String[]{"Overdue tasks", String.valueOf(s.tasksOverdue())});
        rows.add(new String[]{"Tasks due today", String.valueOf(s.tasksDueToday())});
        return rows;
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}