package com.mosaic.backend.inventory;

import com.mosaic.backend.common.TenantEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "inventory_item")
@Getter @Setter
public class InventoryItem extends TenantEntity {

    @Column(nullable = false)
    private String name;

    private String sku;

    private String category;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false)
    private BigDecimal unitPrice = BigDecimal.ZERO;

    @Column(name = "low_stock_at", nullable = false)
    private int lowStockAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InventoryStatus status = InventoryStatus.AVAILABLE;

    @Column(name = "reserved_lead_id")
    private Long reservedLeadId;

    private String notes;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "custom_data", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> customData = new HashMap<>();

    // true for demo items; any real change turns it off so "clear sample data" leaves the item alone
    @Column(name = "is_sample", nullable = false)
    private boolean sample;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}