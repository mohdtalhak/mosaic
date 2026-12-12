package com.mosaic.backend.workflow;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkflowRuleRepository extends JpaRepository<WorkflowRule, Long> {

    List<WorkflowRule> findByCompanyIdOrderByIdAsc(Long companyId);

    List<WorkflowRule> findByCompanyIdAndTriggerTypeAndActiveTrue(Long companyId, WorkflowTrigger triggerType);

    Optional<WorkflowRule> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyIdAndName(Long companyId, String name);
}