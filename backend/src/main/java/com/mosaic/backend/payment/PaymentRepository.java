package com.mosaic.backend.payment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Optional<Payment> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyIdAndCustomerId(Long companyId, Long customerId);

    boolean existsByCompanyIdAndLeadId(Long companyId, Long leadId);
}