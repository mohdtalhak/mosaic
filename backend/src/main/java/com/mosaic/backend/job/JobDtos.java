package com.mosaic.backend.job;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class JobDtos {

    private JobDtos() {}

    // statusId is only used when creating (empty means the first status); later changes use the status endpoint
    public record JobRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 1000) String description,
            Long customerId,
            Long leadId,
            Long assignedUserId,
            @DecimalMin("0") @DecimalMax("999999999") BigDecimal estimateAmount,
            @DecimalMin("0") @DecimalMax("999999999") BigDecimal finalAmount,
            LocalDate dueDate,
            Long statusId,
            Map<String, Object> customData) {}

    public record StatusRequest(@NotNull Long statusId) {}

    public record AssignRequest(Long userId) {}          // empty userId means unassign

    public record NoteRequest(@NotBlank @Size(max = 1000) String content) {}

    public record PartRequest(@NotNull Long itemId, @NotNull @Min(1) @Max(100000) Integer quantity) {}

    public record StatusResponse(Long id, String name, int sortOrder, JobKind kind) {}

    public record JobResponse(Long id, int jobNo, String title, String description,
                              Long statusId, String statusName, JobKind statusKind,
                              Long customerId, String customerName, String customerPhone, Long leadId,
                              Long assignedUserId, String assignedUserName,
                              BigDecimal estimateAmount, BigDecimal finalAmount,
                              LocalDate dueDate, boolean overdue, Instant completedAt,
                              Map<String, Object> customData, Instant createdAt, Instant updatedAt) {}

    public record PartResponse(Long id, Long itemId, String itemName, int quantity,
                               BigDecimal unitPrice, BigDecimal lineTotal) {}

    public record NoteResponse(Long id, String kind, String content, Long createdBy,
                               String createdByName, Instant createdAt) {}

    public record JobDetail(JobResponse job, List<PartResponse> parts, BigDecimal partsTotal,
                            List<NoteResponse> notes) {}

    public record StatusCount(Long statusId, String name, JobKind kind, int count) {}

    public record JobSummary(int open, int overdue, int unassigned, int doneLast30Days,
                             BigDecimal billedLast30Days, List<StatusCount> byStatus) {}
}