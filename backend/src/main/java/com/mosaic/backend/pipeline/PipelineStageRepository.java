package com.mosaic.backend.pipeline;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PipelineStageRepository extends JpaRepository<PipelineStage, Long> {

    List<PipelineStage> findByCompanyIdOrderBySortOrderAsc(Long companyId);

    Optional<PipelineStage> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyIdAndNameIgnoreCase(Long companyId, String name);

    Optional<PipelineStage> findTopByCompanyIdOrderBySortOrderDesc(Long companyId);
}