package com.mosaic.backend.appointment;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;

public final class AppointmentDtos {

    private AppointmentDtos() {}

    public record AppointmentRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 60) String type,
            @NotNull LocalDateTime startsAt,
            @Min(5) @Max(480) Integer durationMin,
            Long customerId,
            Long leadId,
            Long assignedUserId,
            @Size(max = 200) String location,
            @Size(max = 1000) String notes,
            Map<String, Object> customData) {}

    public record StatusRequest(@NotNull AppointmentStatus status) {}

    public record RescheduleRequest(@NotNull LocalDateTime startsAt, @Min(5) @Max(480) Integer durationMin) {}

    public record AppointmentResponse(Long id, String title, String type,
                                      LocalDateTime startsAt, LocalDateTime endsAt, int durationMin,
                                      AppointmentStatus status,
                                      Long customerId, String customerName, String customerPhone,
                                      Long leadId, String leadName,
                                      Long assignedUserId, String assignedUserName,
                                      String location, String notes, boolean needsOutcome,
                                      Map<String, Object> customData, Instant createdAt, Instant updatedAt) {}

    public record AppointmentSummary(int today, int todayDone, int next7Days, int needsOutcome,
                                     int noShowLast30Days) {}
}