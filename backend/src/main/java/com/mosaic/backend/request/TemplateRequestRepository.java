package com.mosaic.backend.request;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TemplateRequestRepository extends JpaRepository<TemplateRequest, Long> {
    List<TemplateRequest> findAllByOrderByCreatedAtDesc();
    List<TemplateRequest> findByStatusOrderByCreatedAtDesc(String status);
    List<TemplateRequest> findByCompanyIdOrderByCreatedAtDesc(Long companyId);
}