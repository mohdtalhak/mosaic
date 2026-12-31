package com.mosaic.backend.notification;

import java.time.Instant;

public record NotificationResponse(Long id, String type, String message, String body,
                                   String linkType, Long linkId, boolean read, Instant createdAt) {

    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getMessage(), n.getBody(),
                n.getLinkType(), n.getLinkId(), n.isRead(), n.getCreatedAt());
    }
}