package com.mosaic.backend.admin;

import com.mosaic.backend.auth.JwtService;
import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import com.mosaic.backend.notification.NotificationService;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import com.mosaic.backend.user.Role;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin/companies")
@RequiredArgsConstructor
public class AdminCompanyController {

    public record CompanySummary(Long id, String name, String businessType, String blueprintCode) {}

    private final AdminKeyGuard guard;
    private final CompanyRepository companyRepository;
    private final AppUserRepository userRepository;
    private final JwtService jwtService;
    private final NotificationService notificationService;

    @GetMapping
    public List<CompanySummary> list(@RequestHeader(value = "X-Admin-Key", required = false) String key,
                                     @RequestParam(required = false) String q) {
        guard.check(key);
        String needle = q == null ? "" : q.trim().toLowerCase();
        return companyRepository.findAll().stream()
                .filter(c -> needle.isEmpty()
                        || (c.getName() != null && c.getName().toLowerCase().contains(needle)))
                .limit(200)
                .map(c -> new CompanySummary(c.getId(), c.getName(), c.getBusinessType(), c.getBlueprintCode()))
                .toList();
    }

    // Signs in as the company's owner so the team can finish a change request with the normal endpoints.
    @PostMapping("/{id}/support-token")
    public Map<String, Object> supportToken(@RequestHeader(value = "X-Admin-Key", required = false) String key,
                                            @PathVariable Long id) {
        guard.check(key);
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        AppUser owner = userRepository.findFirstByCompanyIdAndRoleOrderByIdAsc(id, Role.OWNER)
                .filter(AppUser::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("No active owner for this company"));

        String token = jwtService.generateToken(owner);
        log.warn("SUPPORT TOKEN issued for company {} ({}), owner {}", id, company.getName(), owner.getEmail());
        // The client is always told, so support access is never silent
        notificationService.create(id, "Our support team signed in to your workspace to help with your request.");

        return Map.of("token", token, "companyId", id,
                "companyName", company.getName(), "ownerEmail", owner.getEmail());
    }
}