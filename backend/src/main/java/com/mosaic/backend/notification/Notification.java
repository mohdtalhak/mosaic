package com.mosaic.backend.notification;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "notification")
@Getter
@Setter
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private String type = "INFO";

    // the headline (this column existed before, the screens already show it)
    @Column(nullable = false)
    private String message;

    private String body;

    @Column(name = "link_type")
    private String linkType;

    @Column(name = "link_id")
    private Long linkId;

    @Column(name = "dedupe_key")
    private String dedupeKey;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}