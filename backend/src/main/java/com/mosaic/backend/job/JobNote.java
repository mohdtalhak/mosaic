package com.mosaic.backend.job;

import com.mosaic.backend.common.TenantEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "job_note")
@Getter @Setter
public class JobNote extends TenantEntity {

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(nullable = false)
    private String kind = "NOTE";           // NOTE or STATUS (automatic entries)

    @Column(nullable = false)
    private String content;

    @Column(name = "created_by")
    private Long createdBy;
}