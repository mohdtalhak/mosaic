package com.mosaic.backend.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByCompanyIdOrderByCreatedAtDesc(Long companyId);
    List<Notification> findByCompanyIdAndReadFalse(Long companyId);
    long countByCompanyIdAndReadFalse(Long companyId);
    Optional<Notification> findByIdAndCompanyId(Long id, Long companyId);
}