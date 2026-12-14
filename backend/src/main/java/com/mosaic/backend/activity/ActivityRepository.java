package com.mosaic.backend.activity;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ActivityRepository extends JpaRepository<Activity, Long> {

    List<Activity> findByCompanyIdAndLeadIdOrderByCreatedAtDescIdDesc(Long companyId, Long leadId);

    List<Activity> findByCompanyIdAndCustomerIdOrderByCreatedAtDescIdDesc(Long companyId, Long customerId);

    Optional<Activity> findByIdAndCompanyId(Long id, Long companyId);
}