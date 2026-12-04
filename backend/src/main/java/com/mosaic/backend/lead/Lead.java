package com.mosaic.backend.lead;

import com.mosaic.backend.common.TenantEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "lead")
@Getter @Setter
public class Lead extends TenantEntity {

    @Column(name = "full_name", nullable = false)
    private String fullName;

    private String email;

    private String phone;

    private String source;

    @Column(name = "stage_id", nullable = false)
    private Long stageId;

    @Column(name = "assigned_user_id")
    private Long assignedUserId;

    @Column(name = "customer_id")
    private Long customerId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "custom_data", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> customData = new HashMap<>();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}