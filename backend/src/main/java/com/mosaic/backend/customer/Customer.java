package com.mosaic.backend.customer;

import com.mosaic.backend.common.TenantEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "customer")
@Getter @Setter
public class Customer extends TenantEntity {

    @Column(name = "full_name", nullable = false)
    private String fullName;

    private String email;

    private String phone;

    private String source;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "custom_data", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> customData = new HashMap<>();
}