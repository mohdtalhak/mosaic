package com.mosaic.backend.inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface InventoryItemRepository extends JpaRepository<InventoryItem, Long> {

    List<InventoryItem> findByCompanyIdOrderByNameAsc(Long companyId);

    Optional<InventoryItem> findByIdAndCompanyId(Long id, Long companyId);

    Optional<InventoryItem> findByCompanyIdAndSku(Long companyId, String sku);

    // One atomic statement: two people taking stock at the same time can never push it below zero.
    // Touching a demo item makes it a real one.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update InventoryItem i set i.quantity = i.quantity + :delta, i.updatedAt = :now, i.sample = false "
            + "where i.id = :id and i.companyId = :cid and i.quantity + :delta >= 0")
    int adjust(@Param("id") Long id, @Param("cid") Long companyId,
               @Param("delta") int delta, @Param("now") Instant now);
}