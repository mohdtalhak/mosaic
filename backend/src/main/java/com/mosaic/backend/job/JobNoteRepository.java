package com.mosaic.backend.job;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobNoteRepository extends JpaRepository<JobNote, Long> {

    List<JobNote> findByJobIdAndCompanyIdOrderByCreatedAtDesc(Long jobId, Long companyId);
}