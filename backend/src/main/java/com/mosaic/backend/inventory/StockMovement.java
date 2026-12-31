package com.mosaic.backend.inventory;

import com.mosaic.backend.common.TenantEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "stock_movement")
@Getter @Setter
public class StockMovement extends TenantEntity {

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(nullable = false)
    private int delta;

    private String reason;

    @Column(name = "created_by")
    private Long createdBy;
}