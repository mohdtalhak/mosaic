package com.mosaic.backend.inventory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    List<StockMovement> findByItemIdAndCompanyIdOrderByCreatedAtDesc(Long itemId, Long companyId);
}