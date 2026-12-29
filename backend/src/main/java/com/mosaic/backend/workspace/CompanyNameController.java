package com.mosaic.backend.workspace;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/workspace")
@RequiredArgsConstructor
public class CompanyNameController {

    private final CompanyRepository companyRepository;

    public record NameRequest(@NotBlank @Size(max = 100) String name) {}

    // Owner only (see SecurityConfig). The company always comes from the token.
    @PutMapping("/name")
    public Map<String, Object> rename(@Valid @RequestBody NameRequest req) {
        Company c = companyRepository.findById(TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        c.setName(req.name().trim());
        companyRepository.save(c);
        return Map.of("id", c.getId(), "name", c.getName());
    }
}