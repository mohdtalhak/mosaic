package com.mosaic.backend.activity;

import java.time.Instant;

public record ActivityResponse(Long id, ActivityType type, String content, Long createdBy,
                               String createdByName, Instant createdAt, boolean manual) {

    public static ActivityResponse from(Activity a, String authorName) {
        return new ActivityResponse(a.getId(), a.getType(), a.getContent(), a.getCreatedBy(),
                authorName, a.getCreatedAt(), a.getType().isManual());
    }
}