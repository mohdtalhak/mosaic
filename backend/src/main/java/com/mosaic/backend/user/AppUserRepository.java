package com.mosaic.backend.user;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    boolean existsByEmail(String email);
    boolean existsByEmailIgnoreCase(String email);
    Optional<AppUser> findByEmail(String email);
    boolean existsByIdAndCompanyId(Long id, Long companyId);
    java.util.List<AppUser> findByCompanyIdOrderByCreatedAtAsc(Long companyId);
    Optional<AppUser> findByIdAndCompanyId(Long id, Long companyId);
    Optional<AppUser> findFirstByCompanyIdAndRoleOrderByIdAsc(Long companyId, Role role);
    Optional<AppUser> findByEmailIgnoreCase(String email);
}