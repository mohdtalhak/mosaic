package com.mosaic.backend.job;

import com.mosaic.backend.common.TenantEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "job_part")
@Getter @Setter
public class JobPart extends TenantEntity {

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "item_id")
    private Long itemId;

    @Column(name = "item_name", nullable = false)
    private String itemName;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false)
    private BigDecimal unitPrice = BigDecimal.ZERO;

    @Column(name = "created_by")
    private Long createdBy;
}