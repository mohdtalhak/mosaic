package com.mosaic.backend.admin;

import com.mosaic.backend.auth.JwtService;
import com.mosaic.backend.billing.BillingService;
import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import com.mosaic.backend.notification.NotificationService;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import com.mosaic.backend.user.Role;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/admin/companies")
@RequiredArgsConstructor
public class AdminCompanyController {

    public record CompanySummary(Long id, String name, String businessType, String blueprintCode,
                                 String planStatus, String effectiveStatus,
                                 Instant trialEndsAt, Instant paidUntil, Long daysLeft,
                                 String ownerName, String ownerEmail, int memberCount,
                                 Instant createdAt) {}

    private final AdminKeyGuard guard;
    private final CompanyRepository companyRepository;
    private final AppUserRepository userRepository;
    private final JwtService jwtService;
    private final NotificationService notificationService;
    private final AdminAuditService audit;

    @GetMapping
    public List<CompanySummary> list(@RequestHeader(value = "X-Admin-Key", required = false) String key,
                                     @RequestParam(required = false) String q) {
        guard.check(key);
        String needle = q == null ? "" : q.trim().toLowerCase();
        Instant now = Instant.now();

        Map<Long, List<AppUser>> byCompany = userRepository.findAll().stream()
                .filter(u -> u.getCompanyId() != null)
                .collect(Collectors.groupingBy(AppUser::getCompanyId));

        return companyRepository.findAll().stream()
                .filter(c -> needle.isEmpty()
                        || (c.getName() != null && c.getName().toLowerCase().contains(needle))
                        || byCompany.getOrDefault(c.getId(), List.of()).stream()
                                .anyMatch(u -> u.getEmail() != null && u.getEmail().toLowerCase().contains(needle)))
                .sorted(Comparator.comparing(Company::getId, Comparator.reverseOrder()))
                .limit(200)
                .map(c -> summarize(c, byCompany.getOrDefault(c.getId(), List.of()), now))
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
        Instant expiresAt = jwtService.parse(token).getExpiration().toInstant();
        log.warn("SUPPORT TOKEN issued for company {} ({}), owner {}", id, company.getName(), owner.getEmail());

        // A logged-in platform admin is written to the audit log (the admin key has no person behind it)
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (isPlatformAdmin(auth)) {
            audit.log(auth, "SUPPORT_TOKEN", id, "signed in as owner " + owner.getEmail());
        }
        // The client is always told, so support access is never silent
        notificationService.create(id, "Our support team signed in to your workspace to help with your request.");

        return Map.of("token", token, "companyId", id,
                "companyName", company.getName(), "ownerEmail", owner.getEmail(),
                "expiresAt", expiresAt);
    }

    private CompanySummary summarize(Company c, List<AppUser> users, Instant now) {
        AppUser owner = users.stream()
                .filter(u -> u.getRole() == Role.OWNER)
                .min(Comparator.comparing(AppUser::getId))
                .orElse(null);
        return new CompanySummary(c.getId(), c.getName(), c.getBusinessType(), c.getBlueprintCode(),
                c.getPlanStatus(), BillingService.effectiveStatus(c, now),
                c.getTrialEndsAt(), c.getPaidUntil(), BillingService.daysLeft(c, now),
                owner == null ? null : owner.getFullName(),
                owner == null ? null : owner.getEmail(),
                users.size(), c.getCreatedAt());
    }

    private static boolean isPlatformAdmin(Authentication a) {
        return a != null && a.isAuthenticated()
                && a.getAuthorities().stream().anyMatch(x -> "ROLE_PLATFORM_ADMIN".equals(x.getAuthority()));
    }
}