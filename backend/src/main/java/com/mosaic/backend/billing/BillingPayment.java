package com.mosaic.backend.billing;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity
@Table(name = "billing_payment")
@Getter
@Setter
public class BillingPayment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long companyId;
    private String razorpayOrderId;
    private String razorpayPaymentId;
    private Integer amountPaise;
    private String currency = "INR";
    private String status = "CREATED";
    private Instant createdAt = Instant.now();
    private Instant paidAt;
}