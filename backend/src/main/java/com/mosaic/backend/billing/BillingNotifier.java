package com.mosaic.backend.billing;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BillingNotifier {

    private final JdbcTemplate jdbc;

    public void send(Long companyId, String message) {
        String m = message.length() > 500 ? message.substring(0, 500) : message;
        jdbc.update("insert into notification (company_id, message, is_read, created_at) "
                + "values (?, ?, false, now())", companyId, m);
    }

    // Sends only if this company never got exactly this message. Returns true if it sent.
    public boolean sendOnce(Long companyId, String message) {
        Integer n = jdbc.queryForObject(
                "select count(*) from notification where company_id = ? and message = ?",
                Integer.class, companyId, message);
        if (n != null && n > 0) {
            return false;
        }
        send(companyId, message);
        return true;
    }
}