package com.mosaic.backend.inventory;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public final class InventoryDtos {

    private InventoryDtos() {}

    // quantity is the opening stock; later changes go through the stock endpoint so there is a history
    public record ItemRequest(
            @NotBlank @Size(max = 150) String name,
            @Size(max = 60) String sku,
            @Size(max = 60) String category,
            @Min(0) @Max(1_000_000) Integer quantity,
            @DecimalMin("0") @DecimalMax("999999999") BigDecimal unitPrice,
            @Min(0) @Max(1_000_000) Integer lowStockAt,
            @Size(max = 500) String notes,
            Map<String, Object> customData) {}

    public record ItemUpdate(
            @NotBlank @Size(max = 150) String name,
            @Size(max = 60) String sku,
            @Size(max = 60) String category,
            @DecimalMin("0") @DecimalMax("999999999") BigDecimal unitPrice,
            @Min(0) @Max(1_000_000) Integer lowStockAt,
            @Size(max = 500) String notes,
            Map<String, Object> customData) {}

    public record StatusRequest(@NotNull InventoryStatus status, Long leadId) {}

    public record StockRequest(@NotNull @Min(-1_000_000) @Max(1_000_000) Integer change,
                               @Size(max = 200) String reason) {}

    public record ItemResponse(Long id, String name, String sku, String category, int quantity,
                               BigDecimal unitPrice, int lowStockAt, boolean lowStock,
                               InventoryStatus status, Long reservedLeadId, String notes,
                               Map<String, Object> customData, Instant createdAt, Instant updatedAt) {
        public static ItemResponse from(InventoryItem i) {
            return new ItemResponse(i.getId(), i.getName(), i.getSku(), i.getCategory(), i.getQuantity(),
                    i.getUnitPrice(), i.getLowStockAt(), isLow(i), i.getStatus(), i.getReservedLeadId(),
                    i.getNotes(), i.getCustomData(), i.getCreatedAt(), i.getUpdatedAt());
        }

        static boolean isLow(InventoryItem i) {
            return i.getLowStockAt() > 0 && i.getQuantity() <= i.getLowStockAt()
                    && i.getStatus() == InventoryStatus.AVAILABLE;
        }
    }

    // balanceAfter = how many units the item had right after this movement
    public record MovementResponse(Long id, int delta, String reason, Long createdBy, String createdByName,
                                   Integer balanceAfter, Instant createdAt) {
        public static MovementResponse from(StockMovement m, String createdByName, Integer balanceAfter) {
            return new MovementResponse(m.getId(), m.getDelta(), m.getReason(), m.getCreatedBy(),
                    createdByName, balanceAfter, m.getCreatedAt());
        }

        public static MovementResponse from(StockMovement m) {
            return from(m, null, null);
        }
    }

    public record Summary(int items, long unitsInStock, BigDecimal stockValue,
                          int available, int reserved, int sold, int inactive, int lowStock) {}
}