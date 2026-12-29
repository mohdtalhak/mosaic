package com.mosaic.backend.report;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

/** Reads and writes the daily-report settings (table report_setting). */
@Component
@RequiredArgsConstructor
public class ReportSettingStore {

    public record Setting(boolean enabled, String sendTo) {
    }

    public record Due(Long companyId, String sendTo) {
    }

    private final JdbcTemplate jdbc;

    public Setting get(Long companyId) {
        List<Setting> rows = jdbc.query(
                "select daily_enabled, send_to from report_setting where company_id = ?",
                (rs, i) -> new Setting(rs.getBoolean(1), rs.getString(2)), companyId);
        return rows.isEmpty() ? new Setting(false, null) : rows.get(0);
    }

    public void save(Long companyId, boolean enabled, String sendTo) {
        jdbc.update("""
                insert into report_setting (company_id, daily_enabled, send_to) values (?, ?, ?)
                on conflict (company_id) do update
                set daily_enabled = excluded.daily_enabled, send_to = excluded.send_to
                """, companyId, enabled, sendTo);
    }

    /** Companies that want a report and have not received one today. */
    public List<Due> due(LocalDate today) {
        return jdbc.query("""
                select company_id, send_to from report_setting
                where daily_enabled = true and send_to is not null
                  and (last_sent_on is null or last_sent_on < ?)
                """, (rs, i) -> new Due(rs.getLong(1), rs.getString(2)), Date.valueOf(today));
    }

    public void markSent(Long companyId, LocalDate day) {
        jdbc.update("update report_setting set last_sent_on = ? where company_id = ?", Date.valueOf(day), companyId);
    }
}