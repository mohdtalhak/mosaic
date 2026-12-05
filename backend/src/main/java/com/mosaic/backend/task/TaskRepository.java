package com.mosaic.backend.task;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByCompanyIdOrderByDueDateAscCreatedAtDesc(Long companyId);

    Optional<Task> findByIdAndCompanyId(Long id, Long companyId);
}