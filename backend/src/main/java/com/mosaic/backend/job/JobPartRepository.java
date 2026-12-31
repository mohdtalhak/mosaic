package com.mosaic.backend.job;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobPartRepository extends JpaRepository<JobPart, Long> {

    List<JobPart> findByJobIdAndCompanyIdOrderByIdAsc(Long jobId, Long companyId);

    Optional<JobPart> findByIdAndJobIdAndCompanyId(Long id, Long jobId, Long companyId);
}