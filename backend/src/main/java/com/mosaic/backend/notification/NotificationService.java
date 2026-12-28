package com.mosaic.backend.notification;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository repository;

    public void create(Long companyId, String message) {
        Notification n = new Notification();
        n.setCompanyId(companyId);
        n.setMessage(message.length() > 500 ? message.substring(0, 497) + "..." : message);
        repository.save(n);
    }

    public List<Notification> latest() {
        return repository.findByCompanyIdOrderByCreatedAtDesc(TenantContext.get())
                .stream().limit(50).toList();
    }

    public long unreadCount() {
        return repository.countByCompanyIdAndReadFalse(TenantContext.get());
    }

    @Transactional
    public Notification markRead(Long id) {
        Notification n = repository.findByIdAndCompanyId(id, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        n.setRead(true);
        return repository.save(n);
    }

    @Transactional
    public void markAllRead() {
        List<Notification> unread = repository.findByCompanyIdAndReadFalse(TenantContext.get());
        unread.forEach(n -> n.setRead(true));
        repository.saveAll(unread);
    }
}