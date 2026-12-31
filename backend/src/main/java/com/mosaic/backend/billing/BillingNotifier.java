package com.mosaic.backend.billing;

import com.mosaic.backend.notification.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class BillingNotifier {

    private final JdbcTemplate jdbc;
    private final NotificationService notifications;

    public void send(Long companyId, String message) {
        notifications.toManagers(companyId, null, "BILLING", cut(message), null, null, null, null);
    }

    // Sends only if this company never got exactly this message. Returns true if it sent.
    public boolean sendOnce(Long companyId, String message) {
        String m = cut(message);
        String key = "billing-" + UUID.nameUUIDFromBytes(m.getBytes(StandardCharsets.UTF_8));
        // "message = ?" also catches reminders that were sent before notifications became per-person
        Integer n = jdbc.queryForObject(
                "select count(*) from notification where company_id = ? and (dedupe_key = ? or message = ?)",
                Integer.class, companyId, key, m);
        if (n != null && n > 0) {
            return false;
        }
        notifications.toManagers(companyId, null, "BILLING", m, null, null, null, key);
        return true;
    }

    private static String cut(String message) {
        return message.length() > 500 ? message.substring(0, 500) : message;
    }
}