package com.mosaic.backend.payment;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ReceivePaymentRequest(
        @NotNull PaymentMethod method,
        LocalDate paidDate,
        @Size(max = 100) String reference
) {}