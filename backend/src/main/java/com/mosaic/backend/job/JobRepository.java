package com.mosaic.backend.job;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JobRepository extends JpaRepository<Job, Long> {

    List<Job> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Optional<Job> findByIdAndCompanyId(Long id, Long companyId);

    @Query("select coalesce(max(j.jobNo), 0) from Job j where j.companyId = :cid")
    int maxJobNo(@Param("cid") Long companyId);
}