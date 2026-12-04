package com.mosaic.backend.lead;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeadRepository extends JpaRepository<Lead, Long> {

    List<Lead> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<Lead> findByCompanyIdAndStageIdOrderByCreatedAtDesc(Long companyId, Long stageId);

    Optional<Lead> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyIdAndStageId(Long companyId, Long stageId);
    
    boolean existsByCompanyId(Long companyId);
}