package com.mosaic.backend.task;

import java.time.Instant;
import java.time.LocalDate;

public record TaskResponse(
        Long id, String title, String description, LocalDate dueDate, TaskStatus status,
        boolean overdue, Long assignedUserId, Long leadId, Long customerId,
        Long createdBy, Instant createdAt
) {
    public static TaskResponse from(Task t) {
        boolean overdue = t.getStatus() == TaskStatus.OPEN
                && t.getDueDate() != null && t.getDueDate().isBefore(LocalDate.now());
        return new TaskResponse(t.getId(), t.getTitle(), t.getDescription(), t.getDueDate(),
                t.getStatus(), overdue, t.getAssignedUserId(), t.getLeadId(), t.getCustomerId(),
                t.getCreatedBy(), t.getCreatedAt());
    }
}