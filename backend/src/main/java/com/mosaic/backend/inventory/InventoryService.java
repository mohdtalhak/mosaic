package com.mosaic.backend.inventory;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.customfield.CustomFieldValidator;
import com.mosaic.backend.customfield.EntityType;
import com.mosaic.backend.inventory.InventoryDtos.*;
import com.mosaic.backend.lead.LeadRepository;
import com.mosaic.backend.notification.NotificationService;
import com.mosaic.backend.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryItemRepository items;
    private final StockMovementRepository movements;
    private final LeadRepository leadRepository;
    private final CustomFieldValidator fieldValidator;
    private final NotificationService notifications;
    private final AppUserRepository users;

    public List<ItemResponse> list(InventoryStatus status, String category, String q, boolean lowStock) {
        String needle = q == null || q.isBlank() ? null : q.trim().toLowerCase();
        return items.findByCompanyIdOrderByNameAsc(TenantContext.get()).stream()
                .filter(i -> status == null || i.getStatus() == status)
                .filter(i -> category == null || category.equalsIgnoreCase(i.getCategory()))
                .filter(i -> !lowStock || ItemResponse.isLow(i))
                .filter(i -> needle == null
                        || i.getName().toLowerCase().contains(needle)
                        || (i.getSku() != null && i.getSku().toLowerCase().contains(needle)))
                .map(ItemResponse::from)
                .toList();
    }

    public ItemResponse get(Long id) {
        return ItemResponse.from(find(id));
    }

    public Summary summary() {
        List<InventoryItem> all = items.findByCompanyIdOrderByNameAsc(TenantContext.get());
        int available = 0, reserved = 0, sold = 0, inactive = 0, low = 0;
        long units = 0;
        BigDecimal value = BigDecimal.ZERO;
        for (InventoryItem i : all) {
            switch (i.getStatus()) {
                case AVAILABLE -> available++;
                case RESERVED -> reserved++;
                case SOLD -> sold++;
                case INACTIVE -> inactive++;
            }
            if (i.getStatus() == InventoryStatus.AVAILABLE || i.getStatus() == InventoryStatus.RESERVED) {
                units += i.getQuantity();
                value = value.add(i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())));
            }
            if (ItemResponse.isLow(i)) {
                low++;
            }
        }
        return new Summary(all.size(), units, value, available, reserved, sold, inactive, low);
    }

    @Transactional
    public ItemResponse create(ItemRequest req, Long userId) {
        Long companyId = TenantContext.get();
        String sku = clean(req.sku());
        if (sku != null && items.findByCompanyIdAndSku(companyId, sku).isPresent()) {
            throw new IllegalArgumentException("Another item already has this stock number");
        }
        Map<String, Object> data = req.customData() == null ? new HashMap<>() : new HashMap<>(req.customData());
        fieldValidator.validate(EntityType.ITEM, data);

        InventoryItem i = new InventoryItem();
        i.setCompanyId(companyId);              // from the token, never from the request
        i.setName(req.name().trim());
        i.setSku(sku);
        i.setCategory(clean(req.category()));
        i.setQuantity(req.quantity() == null ? 0 : req.quantity());
        i.setUnitPrice(req.unitPrice() == null ? BigDecimal.ZERO : req.unitPrice());
        i.setLowStockAt(req.lowStockAt() == null ? 0 : req.lowStockAt());
        i.setNotes(clean(req.notes()));
        i.setCustomData(data);
        i = items.save(i);
        if (i.getQuantity() > 0) {
            record(companyId, i.getId(), i.getQuantity(), "Opening stock", userId);
        }
        return ItemResponse.from(i);
    }

    @Transactional
    public ItemResponse update(Long id, ItemUpdate req) {
        InventoryItem i = find(id);
        String sku = clean(req.sku());
        if (sku != null) {
            items.findByCompanyIdAndSku(i.getCompanyId(), sku).ifPresent(other -> {
                if (!other.getId().equals(i.getId())) {
                    throw new IllegalArgumentException("Another item already has this stock number");
                }
            });
        }
        Map<String, Object> data = req.customData() == null ? new HashMap<>() : new HashMap<>(req.customData());
        fieldValidator.validate(EntityType.ITEM, data);

        i.setName(req.name().trim());
        i.setSku(sku);
        i.setCategory(clean(req.category()));
        i.setUnitPrice(req.unitPrice() == null ? BigDecimal.ZERO : req.unitPrice());
        i.setLowStockAt(req.lowStockAt() == null ? 0 : req.lowStockAt());
        i.setNotes(clean(req.notes()));
        i.setCustomData(data);
        i.setUpdatedAt(Instant.now());
        i.setSample(false);                     // an edited demo item now belongs to the owner
        return ItemResponse.from(items.save(i));
    }

    @Transactional
    public ItemResponse changeStatus(Long id, StatusRequest req) {
        InventoryItem i = find(id);
        Long leadId = null;
        if (req.status() == InventoryStatus.RESERVED && req.leadId() != null) {
            leadRepository.findByIdAndCompanyId(req.leadId(), i.getCompanyId())
                    .orElseThrow(() -> new IllegalArgumentException("Invalid leadId"));
            leadId = req.leadId();
        }
        i.setStatus(req.status());
        i.setReservedLeadId(leadId);            // only a reserved item points at a lead
        i.setUpdatedAt(Instant.now());
        i.setSample(false);
        return ItemResponse.from(items.save(i));
    }

    @Transactional
    public ItemResponse adjustStock(Long id, StockRequest req, Long userId) {
        InventoryItem current = find(id);
        if (req.change() == 0) {
            throw new IllegalArgumentException("Change cannot be 0");
        }
        int left = current.getQuantity();
        int rows = items.adjust(id, current.getCompanyId(), req.change(), Instant.now());
        if (rows == 0) {
            throw new IllegalArgumentException("Not enough stock. Only " + left + " left");
        }
        record(current.getCompanyId(), id, req.change(), clean(req.reason()), userId);
        InventoryItem fresh = find(id);
        if (req.change() < 0) {
            notifications.lowStock(fresh);
        }
        return ItemResponse.from(fresh);
    }

    // Newest first. balanceAfter is worked out by walking back from the current quantity.
    public List<MovementResponse> movements(Long id) {
        InventoryItem i = find(id);
        List<StockMovement> list =
                movements.findByItemIdAndCompanyIdOrderByCreatedAtDesc(i.getId(), i.getCompanyId());

        Set<Long> userIds = list.stream().map(StockMovement::getCreatedBy)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> names = new HashMap<>();
        if (!userIds.isEmpty()) {
            users.findAllById(userIds).forEach(u -> names.put(u.getId(), u.getFullName()));
        }

        int balance = i.getQuantity();
        List<MovementResponse> out = new ArrayList<>();
        for (StockMovement m : list) {
            String by = m.getCreatedBy() == null ? null : names.get(m.getCreatedBy());
            out.add(MovementResponse.from(m, by, balance));
            balance -= m.getDelta();
        }
        return out;
    }

    @Transactional
    public void delete(Long id) {
        items.delete(find(id));                 // its stock history goes with it (cascade in the database)
    }

    private void record(Long companyId, Long itemId, int delta, String reason, Long userId) {
        StockMovement m = new StockMovement();
        m.setCompanyId(companyId);
        m.setItemId(itemId);
        m.setDelta(delta);
        m.setReason(reason);
        m.setCreatedBy(userId);
        movements.save(m);
    }

    private InventoryItem find(Long id) {
        return items.findByIdAndCompanyId(id, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Item not found"));
    }

    private static String clean(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}