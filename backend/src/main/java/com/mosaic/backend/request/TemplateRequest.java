package com.mosaic.backend.request;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity
@Table(name = "template_request")
@Getter
@Setter
public class TemplateRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String kind = "NEW_TEMPLATE";
    private String templateCode;
    private String businessType;
    private String details;
    private String contactEmail;
    private String contactName;
    private String status = "NEW";
    private Instant createdAt = Instant.now();
    private Long companyId;      // null when it came from a visitor with no account
    private String adminReply;
    private Instant updatedAt;
}