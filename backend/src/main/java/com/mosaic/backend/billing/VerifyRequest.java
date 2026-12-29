package com.mosaic.backend.billing;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// The 3 values Razorpay Checkout returns: razorpay_order_id, razorpay_payment_id, razorpay_signature
public record VerifyRequest(
        @NotBlank @Size(max = 100) String orderId,
        @NotBlank @Size(max = 100) String paymentId,
        @NotBlank @Size(max = 200) String signature
) {}