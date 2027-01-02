package com.mosaic.backend.report;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Date;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/** Reads and writes the report settings (table report_setting). */
@Component
@RequiredArgsConstructor
public class ReportSettingStore {

    /** sendTo holds one or more emails separated by commas. frequency is DAILY or WEEKLY (Mondays). */
    public record Setting(boolean enabled, String sendTo, LocalDate lastSentOn, String frequency,
                          boolean includeNumbers, boolean includeInsights, boolean includeAttachments) {
        public List<String> emails() {
            if (sendTo == null || sendTo.isBlank()) {
                return List.of();
            }
            return Arrays.stream(sendTo.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        }
    }

    public record Due(Long companyId, String sendTo) {
    }

    private final JdbcTemplate jdbc;

    public Setting get(Long companyId) {
        List<Setting> rows = jdbc.query("""
                select daily_enabled, send_to, last_sent_on, frequency,
                       include_numbers, include_insights, include_attachments
                from report_setting where company_id = ?
                """, (rs, i) -> {
            Date d = rs.getDate(3);
            return new Setting(rs.getBoolean(1), rs.getString(2), d == null ? null : d.toLocalDate(),
                    rs.getString(4), rs.getBoolean(5), rs.getBoolean(6), rs.getBoolean(7));
        }, companyId);
        return rows.isEmpty() ? new Setting(false, null, null, "DAILY", true, true, true) : rows.get(0);
    }

    public void save(Long companyId, boolean enabled, String sendTo, String frequency,
                     boolean includeNumbers, boolean includeInsights, boolean includeAttachments) {
        jdbc.update("""
                insert into report_setting
                    (company_id, daily_enabled, send_to, frequency, include_numbers, include_insights, include_attachments)
                values (?, ?, ?, ?, ?, ?, ?)
                on conflict (company_id) do update
                set daily_enabled = excluded.daily_enabled, send_to = excluded.send_to,
                    frequency = excluded.frequency, include_numbers = excluded.include_numbers,
                    include_insights = excluded.include_insights, include_attachments = excluded.include_attachments
                """, companyId, enabled, sendTo, frequency, includeNumbers, includeInsights, includeAttachments);
    }

    /** Older callers: change only on/off and the address, keep the other options as they are. */
    public void save(Long companyId, boolean enabled, String sendTo) {
        Setting s = get(companyId);
        save(companyId, enabled, sendTo, s.frequency(), s.includeNumbers(), s.includeInsights(), s.includeAttachments());
    }

    /** Companies that want a report and have not received one today. Weekly ones are only due on Mondays. */
    public List<Due> due(LocalDate today) {
        boolean monday = today.getDayOfWeek() == DayOfWeek.MONDAY;
        return jdbc.query("""
                select company_id, send_to from report_setting
                where daily_enabled = true and send_to is not null
                  and (frequency = 'DAILY' or ?)
                  and (last_sent_on is null or last_sent_on < ?)
                """, (rs, i) -> new Due(rs.getLong(1), rs.getString(2)), monday, Date.valueOf(today));
    }

    public void markSent(Long companyId, LocalDate day) {
        jdbc.update("update report_setting set last_sent_on = ? where company_id = ?", Date.valueOf(day), companyId);
    }
}