package com.mosaic.backend.payment;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.customer.CustomerRepository;
import com.mosaic.backend.lead.LeadRepository;
import com.mosaic.backend.notification.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Predicate;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final CustomerRepository customerRepository;
    private final LeadRepository leadRepository;
    private final NotificationService notifications;

    public List<PaymentResponse> list(PaymentStatus status, Long customerId, Long leadId) {
        return paymentRepository.findByCompanyIdOrderByCreatedAtDesc(TenantContext.get()).stream()
                .filter(p -> status == null || p.getStatus() == status)
                .filter(p -> customerId == null || customerId.equals(p.getCustomerId()))
                .filter(p -> leadId == null || leadId.equals(p.getLeadId()))
                .map(PaymentResponse::from)
                .toList();
    }

    public PaymentSummary summary() {
        List<Payment> all = paymentRepository.findByCompanyIdOrderByCreatedAtDesc(TenantContext.get());
        LocalDate today = LocalDate.now();
        Predicate<Payment> received = p -> p.getStatus() == PaymentStatus.RECEIVED;
        Predicate<Payment> pending = p -> p.getStatus() == PaymentStatus.PENDING;
        Predicate<Payment> overdue = p -> pending.test(p) && p.getDueDate() != null && p.getDueDate().isBefore(today);

        return new PaymentSummary(sum(all, received), sum(all, pending), sum(all, overdue),
                all.stream().filter(pending).count(), all.stream().filter(overdue).count());
    }

    public PaymentResponse get(Long id) {
        return PaymentResponse.from(find(id));
    }

    @Transactional
    public PaymentResponse create(PaymentRequest req, Long currentUserId) {
        Long companyId = TenantContext.get();
        checkLinks(companyId, req);

        Payment p = new Payment();
        p.setCompanyId(companyId);              // from the token, never from the request
        p.setCreatedBy(currentUserId);
        apply(p, req);
        return PaymentResponse.from(paymentRepository.save(p));
    }

    @Transactional
    public PaymentResponse update(Long id, PaymentRequest req) {
        Payment p = find(id);
        if (p.getStatus() == PaymentStatus.RECEIVED) {
            throw new IllegalArgumentException("Received payments cannot be edited");
        }
        checkLinks(p.getCompanyId(), req);
        apply(p, req);
        return PaymentResponse.from(paymentRepository.save(p));
    }

    @Transactional
    public PaymentResponse receive(Long id, ReceivePaymentRequest req) {
        Payment p = find(id);
        if (p.getStatus() == PaymentStatus.RECEIVED) {
            throw new IllegalArgumentException("Payment is already received");
        }
        p.setStatus(PaymentStatus.RECEIVED);
        p.setMethod(req.method());
        p.setPaidDate(req.paidDate() != null ? req.paidDate() : LocalDate.now());
        if (req.reference() != null && !req.reference().isBlank()) {
            p.setReference(req.reference().trim());
        }
        p.setUpdatedAt(Instant.now());
        Payment saved = paymentRepository.save(p);
        notifications.toManagers(saved.getCompanyId(), NotificationService.currentUserId(),
                "PAYMENT_RECEIVED", "Payment received: " + saved.getAmount().stripTrailingZeros().toPlainString(),
                saved.getNote(), "PAYMENT", saved.getId(), null);
        return PaymentResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        paymentRepository.delete(find(id));
    }

    private Payment find(Long id) {
        return paymentRepository.findByIdAndCompanyId(id, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
    }

    private BigDecimal sum(List<Payment> list, Predicate<Payment> filter) {
        return list.stream().filter(filter).map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // Every id that comes from the request must belong to the caller's own company
    private void checkLinks(Long companyId, PaymentRequest req) {
        if (req.customerId() == null && req.leadId() == null) {
            throw new IllegalArgumentException("Link the payment to a customer or a lead");
        }
        if (req.customerId() != null
                && !customerRepository.existsByIdAndCompanyId(req.customerId(), companyId)) {
            throw new IllegalArgumentException("Invalid customerId");
        }
        if (req.leadId() != null
                && leadRepository.findByIdAndCompanyId(req.leadId(), companyId).isEmpty()) {
            throw new IllegalArgumentException("Invalid leadId");
        }
    }

    private void apply(Payment p, PaymentRequest req) {
        boolean received = req.status() == PaymentStatus.RECEIVED;
        if (received && req.method() == null) {
            throw new IllegalArgumentException("Payment method is required for a received payment");
        }
        p.setCustomerId(req.customerId());
        p.setLeadId(req.leadId());
        p.setAmount(req.amount());
        p.setStatus(req.status());
        p.setDueDate(req.dueDate());
        if (received) {
            p.setMethod(req.method());
            p.setPaidDate(req.paidDate() != null ? req.paidDate() : LocalDate.now());
        } else {
            p.setMethod(null);
            p.setPaidDate(null);
        }
        p.setReference(req.reference());
        p.setNote(req.note());
        p.setUpdatedAt(Instant.now());
    }
}