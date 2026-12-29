package com.mosaic.backend.billing;

import java.time.Instant;

public record BillingStatus(
        String planStatus,        // TRIAL, ACTIVE or EXPIRED
        boolean blocked,
        int priceMonthly,
        String currency,
        String templateCode,
        Instant trialEndsAt,
        Instant paidUntil,
        Long daysLeft             // days until the trial or paid period ends, null for unlimited legacy accounts
) {}    