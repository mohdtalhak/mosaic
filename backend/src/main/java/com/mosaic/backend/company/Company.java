package com.mosaic.backend.company;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "company")
@Getter @Setter
public class Company {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(name = "business_type")
    private String businessType;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "blueprint_code")
    private String blueprintCode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private List<String> modules = new ArrayList<>(List.of("LEADS", "CUSTOMERS", "TASKS", "PAYMENTS"));

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private Map<String, String> labels = new HashMap<>();

    @Column(name = "plan_status", nullable = false)
    private String planStatus = "ACTIVE";

    @Column(name = "trial_ends_at")
    private Instant trialEndsAt;

    @Column(name = "paid_until")
    private Instant paidUntil;
}