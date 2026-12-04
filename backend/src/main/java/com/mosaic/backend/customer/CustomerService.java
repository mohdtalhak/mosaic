package com.mosaic.backend.customer;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.mosaic.backend.customfield.CustomFieldValidator;
import com.mosaic.backend.customfield.EntityType;

import java.util.HashMap;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository repository;
    private final CustomFieldValidator customFieldValidator;

    public List<CustomerResponse> list() {
        return repository.findByCompanyIdOrderByCreatedAtDesc(TenantContext.get())
                .stream().map(CustomerResponse::from).toList();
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
        repository.delete(find(id));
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