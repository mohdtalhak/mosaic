package com.mosaic.backend.renewal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RenewalRepository extends JpaRepository<Renewal, Long> {

    List<Renewal> findByCompanyIdOrderByDueDateAsc(Long companyId);

    Optional<Renewal> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyIdAndJobIdAndTitle(Long companyId, Long jobId, String title);

    // Open renewals whose reminder window has started and that were not reminded yet
    @Query(value = "select * from renewal where company_id = :cid and status = 'OPEN' "
            + "and reminded_on is null and (due_date - remind_days_before) <= :today", nativeQuery = true)
    List<Renewal> findDueForReminder(@Param("cid") Long companyId, @Param("today") LocalDate today);
}