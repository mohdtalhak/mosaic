package com.mosaic.backend.admin;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

// Writes one row every time a platform admin looks at a business's data
@Service
@RequiredArgsConstructor
public class AdminAuditService {

    private final JdbcTemplate jdbc;

    public void log(Authentication auth, String action, Long companyId, String detail) {
        Long adminId = (Long) auth.getPrincipal();
        String email = jdbc.queryForObject("select email from app_user where id = ?", String.class, adminId);
        String text = detail == null ? null : (detail.length() > 500 ? detail.substring(0, 500) : detail);
        jdbc.update("insert into admin_audit_log (admin_user_id, admin_email, action, company_id, detail) "
                + "values (?, ?, ?, ?, ?)", adminId, email, action, companyId, text);
    }
}