package com.mosaic.backend.task;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record TaskRequest(
        @NotBlank @Size(max = 200) String title,
        String description,
        LocalDate dueDate,
        Long assignedUserId,
        Long leadId,
        Long customerId
) {}