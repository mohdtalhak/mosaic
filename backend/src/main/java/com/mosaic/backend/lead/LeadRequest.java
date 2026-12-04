package com.mosaic.backend.lead;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.util.Map;

public record LeadRequest(
        @NotBlank String fullName,
        @Email String email,
        String phone,
        String source,
        Long stageId,
        Long assignedUserId,
        Long customerId,
        Map<String, Object> customData
) {}