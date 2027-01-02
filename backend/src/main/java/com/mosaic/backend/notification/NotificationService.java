package com.mosaic.backend.notification;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.inventory.InventoryItem;
import com.mosaic.backend.inventory.InventoryStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * The bell. Every notification belongs to one person.
 * Sending one never breaks the action that caused it, and a dedupe key stops the same alert
 * from being created twice for the same person.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository repository;
    private final JdbcTemplate jdbc;

    // ---------- reading (for the logged-in user) ----------

    public List<NotificationResponse> list(Long userId, boolean unreadOnly) {
        Long companyId = TenantContext.get();
        List<Notification> found = unreadOnly
                ? repository.findTop50ByUserIdAndCompanyIdAndReadFalseOrderByCreatedAtDesc(userId, companyId)
                : repository.findTop50ByUserIdAndCompanyIdOrderByCreatedAtDesc(userId, companyId);
        return found.stream().map(NotificationResponse::from).toList();
    }

    public long unreadCount(Long userId) {
        return repository.countByUserIdAndCompanyIdAndReadFalse(userId, TenantContext.get());
    }

    @Transactional
    public NotificationResponse markRead(Long id, Long userId) {
        Notification n = repository.findByIdAndUserIdAndCompanyId(id, userId, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        n.setRead(true);
        return NotificationResponse.from(repository.save(n));
    }

    @Transactional
    public void markAllRead(Long userId) {
        repository.markAllRead(userId, TenantContext.get());
    }

    // ---------- deleting (only the logged-in person's own) ----------

    @Transactional
    public void delete(Long id, Long userId) {
        int rows = jdbc.update("delete from notification where id = ? and user_id = ? and company_id = ?",
                id, userId, TenantContext.get());
        if (rows == 0) {
            throw new ResourceNotFoundException("Notification not found");
        }
    }

    /** Removes the notifications the person has already read. Returns how many went. */
    @Transactional
    public int clearRead(Long userId) {
        return jdbc.update("delete from notification where user_id = ? and company_id = ? and is_read = true",
                userId, TenantContext.get());
    }

    /** Removes all of the person's notifications. Returns how many went. */
    @Transactional
    public int clearAll(Long userId) {
        return jdbc.update("delete from notification where user_id = ? and company_id = ?",
                userId, TenantContext.get());
    }

    // ---------- writing ----------

    /** The original method: a message for a company. Now it goes to the company's owners and managers. */
    public void create(Long companyId, String message) {
        toManagers(companyId, null, "INFO", message, null, null, null, null);
    }

    /** One person. Does nothing if the person is not in that company. */
    public void toUser(Long companyId, Long userId, String type, String message, String body,
                       String linkType, Long linkId, String dedupeKey) {
        if (userId == null || companyId == null || message == null) {
            return;
        }
        try {
            jdbc.update("insert into notification "
                            + "(company_id, user_id, type, message, body, link_type, link_id, dedupe_key) "
                            + "select ?::bigint, ?::bigint, ?::varchar, ?::varchar, ?::varchar, ?::varchar, ?::bigint, ?::varchar "
                            + "where exists (select 1 from app_user u where u.id = ? and u.company_id = ?) "
                            + "on conflict (user_id, dedupe_key) do nothing",
                    companyId, userId, type, cut(message, 500), cut(body, 500), linkType, linkId, dedupeKey,
                    userId, companyId);
        } catch (Exception e) {
            log.warn("Notification {} for user {} failed: {}", type, userId, e.getMessage());
        }
    }

    /** Every active owner and manager, except the person who did the thing (they know already). */
    public void toManagers(Long companyId, Long exceptUserId, String type, String message, String body,
                           String linkType, Long linkId, String dedupeKey) {
        try {
            List<Long> ids = jdbc.queryForList(
                    "select id from app_user where company_id = ? and role in ('OWNER','MANAGER') and active",
                    Long.class, companyId);
            for (Long id : ids) {
                if (!id.equals(exceptUserId)) {
                    toUser(companyId, id, type, message, body, linkType, linkId, dedupeKey);
                }
            }
        } catch (Exception e) {
            log.warn("Notification {} for managers of company {} failed: {}", type, companyId, e.getMessage());
        }
    }

    /** Call after stock went down. Alerts owners and managers once a day per item while it stays low. */
    public void lowStock(InventoryItem item) {
        if (item == null || item.getLowStockAt() <= 0 || item.getStatus() != InventoryStatus.AVAILABLE
                || item.getQuantity() > item.getLowStockAt()) {
            return;
        }
        toManagers(item.getCompanyId(), null, "LOW_STOCK", "Low stock: " + item.getName(),
                "Only " + item.getQuantity() + " left (alert level " + item.getLowStockAt() + ")",
                "ITEM", item.getId(), "low-stock-" + item.getId() + "-" + LocalDate.now());
    }

    /** The logged-in user's id, or null when there is none (for example in the 8 AM job). */
    public static Long currentUserId() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.getPrincipal() instanceof Long id ? id : null;
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }
}