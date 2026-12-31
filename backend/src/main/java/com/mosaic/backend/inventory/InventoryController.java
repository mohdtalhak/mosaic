package com.mosaic.backend.inventory;

import com.mosaic.backend.inventory.InventoryDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService service;

    @GetMapping
    public List<ItemResponse> list(@RequestParam(required = false) InventoryStatus status,
                                   @RequestParam(required = false) String category,
                                   @RequestParam(required = false) String q,
                                   @RequestParam(defaultValue = "false") boolean lowStock) {
        return service.list(status, category, q, lowStock);
    }

    @GetMapping("/summary")
    public Summary summary() {
        return service.summary();
    }

    @GetMapping("/{id}")
    public ItemResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/{id}/movements")
    public List<MovementResponse> movements(@PathVariable Long id) {
        return service.movements(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ItemResponse create(@Valid @RequestBody ItemRequest req, Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER");
        return service.create(req, (Long) auth.getPrincipal());
    }

    @PutMapping("/{id}")
    public ItemResponse update(@PathVariable Long id, @Valid @RequestBody ItemUpdate req, Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER");
        return service.update(id, req);
    }

    @PatchMapping("/{id}/status")
    public ItemResponse status(@PathVariable Long id, @Valid @RequestBody StatusRequest req, Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER", "ROLE_SALESPERSON");
        return service.changeStatus(id, req);
    }

    @PostMapping("/{id}/stock")
    public ItemResponse stock(@PathVariable Long id, @Valid @RequestBody StockRequest req, Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER");
        return service.adjustStock(id, req, (Long) auth.getPrincipal());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication auth) {
        requireAny(auth, "ROLE_OWNER", "ROLE_MANAGER");
        service.delete(id);
    }

    private void requireAny(Authentication auth, String... roles) {
        Set<String> allowed = Set.of(roles);
        boolean ok = auth.getAuthorities().stream().anyMatch(a -> allowed.contains(a.getAuthority()));
        if (!ok) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your role cannot do this");
        }
    }
}