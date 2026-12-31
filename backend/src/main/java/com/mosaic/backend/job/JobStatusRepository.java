package com.mosaic.backend.job;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobStatusRepository extends JpaRepository<JobStatus, Long> {

    List<JobStatus> findByCompanyIdOrderBySortOrderAsc(Long companyId);

    Optional<JobStatus> findByIdAndCompanyId(Long id, Long companyId);
}