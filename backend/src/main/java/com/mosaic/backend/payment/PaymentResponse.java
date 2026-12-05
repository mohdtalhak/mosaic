package com.mosaic.backend.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record PaymentResponse(
        Long id, Long customerId, Long leadId, BigDecimal amount, PaymentStatus status,
        PaymentMethod method, LocalDate dueDate, LocalDate paidDate, boolean overdue,
        String reference, String note, Long createdBy, Instant createdAt
) {
    public static PaymentResponse from(Payment p) {
        boolean overdue = p.getStatus() == PaymentStatus.PENDING
                && p.getDueDate() != null && p.getDueDate().isBefore(LocalDate.now());
        return new PaymentResponse(p.getId(), p.getCustomerId(), p.getLeadId(), p.getAmount(),
                p.getStatus(), p.getMethod(), p.getDueDate(), p.getPaidDate(), overdue,
                p.getReference(), p.getNote(), p.getCreatedBy(), p.getCreatedAt());
    }
}