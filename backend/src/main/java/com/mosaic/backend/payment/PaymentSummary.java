package com.mosaic.backend.payment;

import java.math.BigDecimal;

public record PaymentSummary(BigDecimal receivedTotal, BigDecimal pendingTotal, BigDecimal overdueTotal,
                             long pendingCount, long overdueCount) {}