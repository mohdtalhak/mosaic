package com.mosaic.backend.billing;

import com.mosaic.backend.blueprint.Blueprint;
import com.mosaic.backend.blueprint.BlueprintRepository;
import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class BillingService {

    public static final int TRIAL_DAYS = 14;
    public static final int PLAN_DAYS = 30;
    public static final int DEFAULT_PRICE = 149;

    private final CompanyRepository companyRepository;
    private final BlueprintRepository blueprintRepository;
    private final BillingPaymentRepository paymentRepository;
    private final RazorpayClient razorpay;

    // TRIAL / ACTIVE / EXPIRED. Companies with ACTIVE and no end date (old demo data) never expire.
    public static String effectiveStatus(Company c, Instant now) {
        if ("ACTIVE".equals(c.getPlanStatus())) {
            return (c.getPaidUntil() == null || c.getPaidUntil().isAfter(now)) ? "ACTIVE" : "EXPIRED";
        }
        return (c.getTrialEndsAt() != null && c.getTrialEndsAt().isAfter(now)) ? "TRIAL" : "EXPIRED";
    }

    public static boolean isBlocked(Company c) {
        return "EXPIRED".equals(effectiveStatus(c, Instant.now()));
    }

    // Whole days left in the trial (or in the paid time). null = no end date.
    public static Long daysLeft(Company c, Instant now) {
        Instant end = "ACTIVE".equals(c.getPlanStatus()) ? c.getPaidUntil() : c.getTrialEndsAt();
        return end == null ? null
                : Math.max(0L, (Duration.between(now, end).getSeconds() + 86399) / 86400);
    }

    public BillingStatus status() {
        Company c = currentCompany();
        Instant now = Instant.now();
        String eff = effectiveStatus(c, now);
        return new BillingStatus(eff, "EXPIRED".equals(eff), priceOf(c), "INR",
                c.getBlueprintCode(), c.getTrialEndsAt(), c.getPaidUntil(), daysLeft(c, now));
    }

    @Transactional
    public OrderResponse createOrder() {
        Company c = currentCompany();
        int amountPaise = priceOf(c) * 100;
        String receipt = "mc" + c.getId() + "-" + (System.currentTimeMillis() / 1000);
        String orderId = razorpay.createOrder(amountPaise, receipt, c.getId());

        BillingPayment p = new BillingPayment();
        p.setCompanyId(c.getId());
        p.setRazorpayOrderId(orderId);
        p.setAmountPaise(amountPaise);
        paymentRepository.save(p);

        return new OrderResponse(orderId, amountPaise, "INR", razorpay.keyId(),
                c.getName(), "Mosaic plan, " + PLAN_DAYS + " days");
    }

    @Transactional
    public BillingStatus verify(VerifyRequest req) {
        BillingPayment p = paymentRepository
                .findByRazorpayOrderIdAndCompanyId(req.orderId(), TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        if ("PAID".equals(p.getStatus())) {
            return status();                 // already counted, never extend twice
        }
        if (!razorpay.validSignature(req.orderId(), req.paymentId(), req.signature())) {
            throw new IllegalArgumentException("Payment signature check failed");
        }
        Instant now = Instant.now();
        p.setStatus("PAID");
        p.setRazorpayPaymentId(req.paymentId());
        p.setPaidAt(now);
        paymentRepository.save(p);

        // The new 30 days start after whatever the company has left (paid time or trial)
        Company c = currentCompany();
        Instant base = now;
        if (c.getPaidUntil() != null && c.getPaidUntil().isAfter(base)) {
            base = c.getPaidUntil();
        }
        if ("TRIAL".equals(c.getPlanStatus()) && c.getTrialEndsAt() != null && c.getTrialEndsAt().isAfter(base)) {
            base = c.getTrialEndsAt();
        }
        c.setPlanStatus("ACTIVE");
        c.setPaidUntil(base.plus(PLAN_DAYS, ChronoUnit.DAYS));
        companyRepository.save(c);
        return status();
    }

    // Monthly price of this company's template (or the default)
    public int priceOf(Company c) {
        if (c.getBlueprintCode() == null) {
            return DEFAULT_PRICE;
        }
        return blueprintRepository.findByCode(c.getBlueprintCode())
                .map(Blueprint::getPriceMonthly).orElse(DEFAULT_PRICE);
    }

    private Company currentCompany() {
        return companyRepository.findById(TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
    }
}