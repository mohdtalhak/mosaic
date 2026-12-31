package com.mosaic.backend.user;

import com.mosaic.backend.common.TenantEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity
@Table(name = "app_user")
@Getter @Setter
public class AppUser extends TenantEntity {

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "password_changed_at")
    private Instant passwordChangedAt;

    @Column(name = "google_sub")
    private String googleSub;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;
}