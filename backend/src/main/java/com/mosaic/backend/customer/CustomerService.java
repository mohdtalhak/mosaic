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
import com.mosaic.backend.common.PageResult;
import com.mosaic.backend.common.PageUtil;
import com.mosaic.backend.common.SearchUtil;
import java.util.Comparator;
import com.mosaic.backend.activity.ActivityService;
import com.mosaic.backend.activity.ActivityType;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository repository;
    private final CustomFieldValidator customFieldValidator;
    private final PaymentRepository paymentRepository;
    private final ActivityService activityService;

    public PageResult<CustomerResponse> list(String q, String sort, String dir, Integer page, Integer size) {
        PageUtil.checkSort(sort, dir);
        String needle = SearchUtil.normalize(q);
        List<CustomerResponse> all = repository.findByCompanyIdOrderByCreatedAtDesc(TenantContext.get()).stream()
                .filter(c -> needle == null || SearchUtil.matches(needle, c.getFullName(), c.getEmail(), c.getPhone()))
                .map(CustomerResponse::from)
                .toList();
        return PageUtil.paginate(sorted(all, sort, dir), page, size);
    }

    private List<CustomerResponse> sorted(List<CustomerResponse> list, String sort, String dir) {
        boolean byName = "name".equalsIgnoreCase(sort);
        Comparator<CustomerResponse> cmp = byName
                ? Comparator.comparing(CustomerResponse::fullName, String.CASE_INSENSITIVE_ORDER)
                : Comparator.comparing(CustomerResponse::createdAt);
        boolean asc = dir != null ? "asc".equalsIgnoreCase(dir) : byName;   // name starts A-Z, created starts newest first
        return list.stream().sorted(asc ? cmp : cmp.reversed()).toList();
    }

    public CustomerResponse get(Long id) {
        return CustomerResponse.from(find(id));
    }

    @Transactional
    public CustomerResponse create(CustomerRequest req) {
        Customer c = new Customer();
        c.setCompanyId(TenantContext.get());   // taken from the token, never from the request
        apply(c, req);
        Customer saved = repository.save(c);
        activityService.logForCustomer(saved.getCompanyId(), saved.getId(),
                ActivityType.CREATED, "Customer created");
        return CustomerResponse.from(saved);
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