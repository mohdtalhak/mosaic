package com.mosaic.backend.billing;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface BillingPaymentRepository extends JpaRepository<BillingPayment, Long> {
    Optional<BillingPayment> findByRazorpayOrderIdAndCompanyId(String razorpayOrderId, Long companyId);
}