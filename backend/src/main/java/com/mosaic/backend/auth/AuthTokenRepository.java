package com.mosaic.backend.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface AuthTokenRepository extends JpaRepository<AuthToken, Long> {

    Optional<AuthToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from AuthToken t where t.userId = :userId and t.purpose = :purpose and t.usedAt is null")
    void deleteUnused(@Param("userId") Long userId, @Param("purpose") AuthToken.Purpose purpose);

    // Returns 1 only for the first caller: a link can never be used twice, even by two clicks at once
    @Modifying
    @Query("update AuthToken t set t.usedAt = :now where t.id = :id and t.usedAt is null and t.expiresAt > :now")
    int markUsed(@Param("id") Long id, @Param("now") Instant now);
}