package com.mosaic.backend.workspace;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class WorkspaceService {

    public static final List<String> ALL_MODULES = List.of(
            "LEADS", "CUSTOMERS", "TASKS", "PAYMENTS", "INVENTORY", "APPOINTMENTS", "JOBS", "RENEWALS");

    private static final Map<String, String> DEFAULT_LABELS = new LinkedHashMap<>();

    static {
        DEFAULT_LABELS.put("lead", "Lead");
        DEFAULT_LABELS.put("leads", "Leads");
        DEFAULT_LABELS.put("customer", "Customer");
        DEFAULT_LABELS.put("customers", "Customers");
        DEFAULT_LABELS.put("task", "Task");
        DEFAULT_LABELS.put("tasks", "Tasks");
        DEFAULT_LABELS.put("payment", "Payment");
        DEFAULT_LABELS.put("payments", "Payments");
        // stock
        DEFAULT_LABELS.put("item", "Item");
        DEFAULT_LABELS.put("items", "Items");
        DEFAULT_LABELS.put("inventory", "Stock");
        DEFAULT_LABELS.put("sku", "SKU");
        DEFAULT_LABELS.put("statusAvailable", "Available");
        DEFAULT_LABELS.put("statusReserved", "Reserved");
        DEFAULT_LABELS.put("statusSold", "Sold");
        DEFAULT_LABELS.put("statusInactive", "Inactive");
        // jobs and the person who does the work
        DEFAULT_LABELS.put("job", "Job");
        DEFAULT_LABELS.put("jobs", "Jobs");
        DEFAULT_LABELS.put("jobPrefix", "JC");
        DEFAULT_LABELS.put("staff", "Staff");
        // appointments and renewals
        DEFAULT_LABELS.put("appointment", "Appointment");
        DEFAULT_LABELS.put("appointments", "Appointments");
        DEFAULT_LABELS.put("renewal", "Renewal");
        DEFAULT_LABELS.put("renewals", "Renewals");
    }

    private final CompanyRepository companyRepository;

    public Company currentCompany() {
        return companyRepository.findById(TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
    }

    // Always returns every label: the company's own, with defaults filling the gaps
    public Map<String, String> labelsOf(Company company) {
        Map<String, String> out = new LinkedHashMap<>(DEFAULT_LABELS);
        company.getLabels().forEach((key, value) -> {
            if (DEFAULT_LABELS.containsKey(key)) {
                out.put(key, value);
            }
        });
        return out;
    }

    // True if the app knows this label key (template personalization uses this too)
    public static boolean isLabelKey(String key) {
        return key != null && DEFAULT_LABELS.containsKey(key);
    }

    public boolean isEnabled(Long companyId, String module) {
        return companyRepository.findById(companyId)
                .map(c -> c.getModules().contains(module))
                .orElse(false);
    }

    @Transactional
    public Company updateSettings(SettingsRequest req) {
        Company c = currentCompany();

        List<String> modules = req.modules().stream().map(String::toUpperCase).distinct().toList();
        if (modules.isEmpty()) {
            throw new IllegalArgumentException("At least one module must stay on");
        }
        for (String m : modules) {
            if (!ALL_MODULES.contains(m)) {
                throw new IllegalArgumentException("Unknown module: " + m);
            }
        }
        c.setModules(new ArrayList<>(modules));

        if (req.labels() != null) {          // sending labels replaces the custom ones; leaving it out keeps them
            Map<String, String> clean = new HashMap<>();
            for (Map.Entry<String, String> e : req.labels().entrySet()) {
                if (!DEFAULT_LABELS.containsKey(e.getKey())) {
                    throw new IllegalArgumentException("Unknown label key: " + e.getKey());
                }
                String value = e.getValue() == null ? "" : e.getValue().trim();
                if (value.isEmpty() || value.length() > 40) {
                    throw new IllegalArgumentException("Labels must be 1 to 40 characters");
                }
                clean.put(e.getKey(), value);
            }
            c.setLabels(clean);
        }
        return companyRepository.save(c);
    }
}