package com.mosaic.backend.admin;

import com.mosaic.backend.blueprint.Blueprint;
import com.mosaic.backend.blueprint.BlueprintRepository;
import com.mosaic.backend.blueprint.BlueprintResponse;
import com.mosaic.backend.blueprint.BlueprintService;
import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TemplateAdminService {

    private final BlueprintRepository blueprintRepository;
    private final BlueprintService blueprintService;
    private final CompanyRepository companyRepository;
    private final TransactionTemplate tx;

    public BlueprintResponse create(PublishTemplateRequest r) {
        validateMeta(r);
        if (blueprintRepository.findByCode(r.code()).isPresent()) {
            throw bad("Template code '" + r.code() + "' already exists. Use PUT to update it.");
        }
        TemplateValidator.validate(r.definition());
        testInstall(r, false);

        Blueprint bp = new Blueprint();
        bp.setCode(r.code());
        fill(bp, r);
        return BlueprintResponse.from(blueprintRepository.save(bp));
    }

    public BlueprintResponse update(String code, PublishTemplateRequest r) {
        validateMeta(r);
        if (!code.equals(r.code())) {
            throw bad("code in the body must match the code in the URL");
        }
        if (blueprintRepository.findByCode(code).isEmpty()) {
            throw new ResourceNotFoundException("Template not found");
        }
        TemplateValidator.validate(r.definition());
        testInstall(r, true);

        Blueprint bp = blueprintRepository.findByCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Template not found"));
        fill(bp, r);
        return BlueprintResponse.from(blueprintRepository.save(bp));
    }

    public BlueprintResponse setPrice(String code, Integer price) {
        if (price == null) {
            throw bad("priceMonthly is required");
        }
        checkPrice(price);
        Blueprint bp = blueprintRepository.findByCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Template not found"));
        bp.setPriceMonthly(price);
        return BlueprintResponse.from(blueprintRepository.save(bp));
    }

    // Everything as a publish body, so it can be pasted back into POST (backup / move to another DB)
    public List<PublishTemplateRequest> exportAll() {
        return blueprintRepository.findAllByOrderByNameAsc().stream()
                .map(b -> new PublishTemplateRequest(b.getCode(), b.getName(), b.getDescription(),
                        b.getBusinessType(), b.getPriceMonthly(), b.getDefinition()))
                .toList();
    }

    // Installs the template (with sample data) into a throwaway company, then rolls it all back.
    private void testInstall(PublishTemplateRequest r, boolean update) {
        try {
            tx.executeWithoutResult(status -> {
                Blueprint bp;
                if (update) {
                    bp = blueprintRepository.findByCode(r.code())
                            .orElseThrow(() -> new ResourceNotFoundException("Template not found"));
                } else {
                    bp = new Blueprint();
                    bp.setCode(r.code());
                }
                fill(bp, r);
                blueprintRepository.save(bp);

                Company temp = new Company();
                temp.setName("__template_check__");
                temp.setBusinessType("CHECK");
                companyRepository.save(temp);

                blueprintService.applyToCompany(temp.getId(), r.code(), true);
                status.setRollbackOnly();   // always discard the test data
            });
        } catch (RuntimeException e) {
            throw bad("Test install failed, nothing was saved. Reason: " + rootMessage(e));
        }
    }

    private static void fill(Blueprint bp, PublishTemplateRequest r) {
        bp.setName(r.name().trim());
        bp.setDescription(r.description());
        bp.setBusinessType(r.businessType() != null && !r.businessType().isBlank()
                ? r.businessType().trim()
                : r.code().toUpperCase().replace('-', '_'));
        if (r.priceMonthly() != null) {
            bp.setPriceMonthly(r.priceMonthly());
        }
        bp.setDefinition(r.definition());
    }

    private static void validateMeta(PublishTemplateRequest r) {
        if (r == null || r.code() == null || !r.code().matches("[a-z0-9-]{2,40}")) {
            throw bad("code must be 2-40 characters: lowercase letters, digits and hyphens");
        }
        if (r.name() == null || r.name().isBlank() || r.name().length() > 100) {
            throw bad("name is required (max 100 characters)");
        }
        if (r.description() != null && r.description().length() > 300) {
            throw bad("description is too long (max 300 characters)");
        }
        if (r.businessType() != null && r.businessType().length() > 100) {
            throw bad("businessType is too long (max 100 characters)");
        }
        checkPrice(r.priceMonthly());
        if (r.definition() == null) {
            throw bad("definition is required");
        }
    }

    private static void checkPrice(Integer p) {
        if (p != null && (p < 1 || p > 5000)) {
            throw bad("priceMonthly must be between 1 and 5000 (rupees)");
        }
    }

    private static IllegalArgumentException bad(String message) {
        return new IllegalArgumentException(message);
    }

    private static String rootMessage(Throwable t) {
        Throwable r = t;
        while (r.getCause() != null && r.getCause() != r) {
            r = r.getCause();
        }
        return r.getMessage() != null ? r.getMessage() : r.getClass().getSimpleName();
    }
}