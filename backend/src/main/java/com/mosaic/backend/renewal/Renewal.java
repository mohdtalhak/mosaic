package com.mosaic.backend.renewal;

import com.mosaic.backend.common.TenantEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "renewal")
@Getter @Setter
public class Renewal extends TenantEntity {

    @Column(nullable = false)
    private String title;

    private String kind;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RenewalStatus status = RenewalStatus.OPEN;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "lead_id")
    private Long leadId;

    @Column(name = "item_id")
    private Long itemId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "assigned_user_id")
    private Long assignedUserId;

    @Column(name = "remind_days_before", nullable = false)
    private int remindDaysBefore = 7;

    @Column(name = "repeat_months")
    private Integer repeatMonths;

    private String notes;

    // the day the reminder task was created (empty until then)
    @Column(name = "reminded_on")
    private LocalDate remindedOn;

    @Column(name = "task_id")
    private Long taskId;

    @Column(name = "completed_at")
    private Instant completedAt;

    // true for demo rows; any real change turns it off
    @Column(name = "is_sample", nullable = false)
    private boolean sample;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}