package com.mosaic.backend.job;

import com.mosaic.backend.common.TenantEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "job")
@Getter @Setter
public class Job extends TenantEntity {

    @Column(name = "job_no", nullable = false)
    private int jobNo;

    @Column(nullable = false)
    private String title;

    private String description;

    @Column(name = "status_id", nullable = false)
    private Long statusId;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "lead_id")
    private Long leadId;

    @Column(name = "assigned_user_id")
    private Long assignedUserId;

    @Column(name = "estimate_amount")
    private BigDecimal estimateAmount;

    @Column(name = "final_amount")
    private BigDecimal finalAmount;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "completed_at")
    private Instant completedAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "custom_data", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> customData = new HashMap<>();

    // true for demo rows; any real change turns it off so "clear sample data" leaves the job alone
    @Column(name = "is_sample", nullable = false)
    private boolean sample;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}