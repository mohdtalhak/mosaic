package com.mosaic.backend.renewal;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.time.LocalDate;

public final class RenewalDtos {

    private RenewalDtos() {}

    public record RenewalRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 60) String kind,
            @NotNull LocalDate dueDate,
            Long customerId,
            Long leadId,
            Long itemId,
            Long jobId,
            Long assignedUserId,
            @Min(0) @Max(365) Integer remindDaysBefore,     // empty means 7
            @Min(1) @Max(120) Integer repeatMonths,          // empty means it does not repeat
            @Size(max = 1000) String notes) {}

    public record RenewalResponse(Long id, String title, String kind, LocalDate dueDate,
                                  long daysLeft, boolean overdue, RenewalStatus status,
                                  Long customerId, String customerName, String customerPhone,
                                  Long leadId, Long itemId, String itemName, Long jobId,
                                  Long assignedUserId, String assignedUserName,
                                  int remindDaysBefore, Integer repeatMonths, String notes,
                                  Long taskId, LocalDate remindedOn, Instant completedAt, Instant createdAt) {}

    // next is the repeat that was created automatically (empty when the renewal does not repeat)
    public record DoneResult(RenewalResponse renewal, RenewalResponse next) {}

    public record RenewalSummary(int open, int overdue, int dueIn7Days, int dueIn30Days, int doneLast30Days) {}
}