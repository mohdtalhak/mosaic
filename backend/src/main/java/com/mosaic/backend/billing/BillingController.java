package com.mosaic.backend.billing;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/billing")
@RequiredArgsConstructor
public class BillingController {

    private final BillingService service;

    @GetMapping("/status")
    public BillingStatus status() {
        return service.status();
    }

    @PostMapping("/orders")
    public OrderResponse createOrder() {
        return service.createOrder();
    }

    @PostMapping("/verify")
    public BillingStatus verify(@Valid @RequestBody VerifyRequest req) {
        return service.verify(req);
    }
}