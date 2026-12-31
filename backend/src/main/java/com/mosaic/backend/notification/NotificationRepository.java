package com.mosaic.backend.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findTop50ByUserIdAndCompanyIdOrderByCreatedAtDesc(Long userId, Long companyId);

    List<Notification> findTop50ByUserIdAndCompanyIdAndReadFalseOrderByCreatedAtDesc(Long userId, Long companyId);

    long countByUserIdAndCompanyIdAndReadFalse(Long userId, Long companyId);

    Optional<Notification> findByIdAndUserIdAndCompanyId(Long id, Long userId, Long companyId);

    @Modifying(clearAutomatically = true)
    @Query("update Notification n set n.read = true "
            + "where n.userId = :uid and n.companyId = :cid and n.read = false")
    int markAllRead(@Param("uid") Long userId, @Param("cid") Long companyId);
}