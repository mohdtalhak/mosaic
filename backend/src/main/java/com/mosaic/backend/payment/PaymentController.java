package com.mosaic.backend.payment;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService service;

    @GetMapping
    public List<PaymentResponse> list(@RequestParam(required = false) PaymentStatus status,
                                      @RequestParam(required = false) Long customerId,
                                      @RequestParam(required = false) Long leadId) {
        return service.list(status, customerId, leadId);
    }

    @GetMapping("/summary")
    public PaymentSummary summary() {
        return service.summary();
    }

    @GetMapping("/{id}")
    public PaymentResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse create(@Valid @RequestBody PaymentRequest req, Authentication auth) {
        return service.create(req, (Long) auth.getPrincipal());
    }

    @PutMapping("/{id}")
    public PaymentResponse update(@PathVariable Long id, @Valid @RequestBody PaymentRequest req) {
        return service.update(id, req);
    }

    @PatchMapping("/{id}/receive")
    public PaymentResponse receive(@PathVariable Long id, @Valid @RequestBody ReceivePaymentRequest req) {
        return service.receive(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}