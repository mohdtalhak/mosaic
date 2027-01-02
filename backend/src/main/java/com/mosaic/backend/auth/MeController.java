package com.mosaic.backend.auth;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class MeController {

    private final AppUserRepository userRepository;
    private final CompanyRepository companyRepository;

    @GetMapping("/api/me")
    public Map<String, Object> me(Authentication authentication) {
        AppUser u = userRepository.findById((Long) authentication.getPrincipal())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Company c = companyRepository.findById(u.getCompanyId())
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        boolean platformAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_PLATFORM_ADMIN".equals(a.getAuthority()));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("userId", u.getId());
        out.put("companyId", u.getCompanyId());
        out.put("fullName", u.getFullName());
        out.put("email", u.getEmail());
        out.put("role", u.getRole().name());
        out.put("companyName", c.getName());
        out.put("platformAdmin", platformAdmin);
        out.put("authorities", authentication.getAuthorities().toString());
        return out;
    }
}