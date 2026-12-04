package com.mosaic.backend.lead;

import java.time.Instant;
import java.util.Map;

public record LeadResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        String source,
        Long stageId,
        String stageName,
        Long assignedUserId,
        Long customerId,
        Map<String, Object> customData,
        Instant createdAt
) {
    public static LeadResponse from(Lead l, String stageName) {
        return new LeadResponse(l.getId(), l.getFullName(), l.getEmail(), l.getPhone(),
                l.getSource(), l.getStageId(), stageName, l.getAssignedUserId(),
                l.getCustomerId(), l.getCustomData(), l.getCreatedAt());
    }
}