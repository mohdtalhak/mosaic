package com.mosaic.backend.customfield;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomFieldRepository extends JpaRepository<CustomFieldDefinition, Long> {

    List<CustomFieldDefinition> findByCompanyIdOrderByIdAsc(Long companyId);

    List<CustomFieldDefinition> findByCompanyIdAndEntityTypeOrderByIdAsc(Long companyId, EntityType entityType);

    Optional<CustomFieldDefinition> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyIdAndEntityTypeAndFieldKey(Long companyId, EntityType entityType, String fieldKey);
}