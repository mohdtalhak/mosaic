package com.mosaic.backend.payment;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PaymentRequest(
        Long customerId,
        Long leadId,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @NotNull PaymentStatus status,
        PaymentMethod method,
        LocalDate dueDate,
        LocalDate paidDate,
        @Size(max = 100) String reference,
        @Size(max = 255) String note
) {}