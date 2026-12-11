package com.mosaic.backend.customer;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.mosaic.backend.customfield.CustomFieldValidator;
import com.mosaic.backend.customfield.EntityType;
import com.mosaic.backend.payment.PaymentRepository;

import java.util.HashMap;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository repository;
    private final CustomFieldValidator customFieldValidator;
    private final PaymentRepository paymentRepository;

    public List<CustomerResponse> list(String q) {
        String needle = com.mosaic.backend.common.SearchUtil.normalize(q);
        return repository.findByCompanyIdOrderByCreatedAtDesc(TenantContext.get()).stream()
                .filter(c -> needle == null || com.mosaic.backend.common.SearchUtil.matches(
                        needle, c.getFullName(), c.getEmail(), c.getPhone()))
                .map(CustomerResponse::from)
                .toList();
    }

    public CustomerResponse get(Long id) {
        return CustomerResponse.from(find(id));
    }

    @Transactional
    public CustomerResponse create(CustomerRequest req) {
        Customer c = new Customer();
        c.setCompanyId(TenantContext.get());   // taken from the token, never from the request
        apply(c, req);
        return CustomerResponse.from(repository.save(c));
    }

    @Transactional
    public CustomerResponse update(Long id, CustomerRequest req) {
        Customer c = find(id);
        apply(c, req);
        return CustomerResponse.from(repository.save(c));
    }

    @Transactional
    public void delete(Long id) {
        Customer c = find(id);
        if (paymentRepository.existsByCompanyIdAndCustomerId(c.getCompanyId(), c.getId())) {
            throw new IllegalArgumentException("This customer has payments and cannot be deleted");
        }
        repository.delete(c);
    }

    private Customer find(Long id) {
        return repository.findByIdAndCompanyId(id, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
    }

    private void apply(Customer c, CustomerRequest req) {
        customFieldValidator.validate(EntityType.CUSTOMER, req.customData());
        c.setFullName(req.fullName());
        c.setEmail(req.email());
        c.setPhone(req.phone());
        c.setSource(req.source());
        c.setCustomData(req.customData() != null ? req.customData() : new HashMap<>());
    }
}