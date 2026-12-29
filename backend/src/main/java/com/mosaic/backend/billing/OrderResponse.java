package com.mosaic.backend.billing;

public record OrderResponse(
        String orderId,
        int amount,              // in paise, as Razorpay Checkout wants it
        String currency,
        String keyId,
        String companyName,
        String description
) {}