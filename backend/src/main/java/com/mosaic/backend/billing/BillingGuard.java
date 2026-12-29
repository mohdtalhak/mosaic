package com.mosaic.backend.billing;

import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.company.Company;
import com.mosaic.backend.company.CompanyRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import java.util.List;

@Component
@RequiredArgsConstructor
public class BillingGuard implements HandlerInterceptor {

    // A blocked company can still sign in, see its status, pay, and read its settings
    private static final List<String> ALWAYS_OPEN = List.of(
            "/api/billing", "/api/me", "/api/notifications", "/api/workspace/config",
            "/api/blueprints", "/api/account", "/api/public", "/api/admin", "/api/auth");

    private final CompanyRepository companyRepository;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        Long companyId = TenantContext.get();
        if (companyId == null) {
            return true;                         // not logged in, so security handles it
        }
        String path = request.getRequestURI();
        for (String open : ALWAYS_OPEN) {
            if (path.equals(open) || path.startsWith(open + "/")) {
                return true;
            }
        }
        Company company = companyRepository.findById(companyId).orElse(null);
        if (company == null || !BillingService.isBlocked(company)) {
            return true;
        }
        response.setStatus(402);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"Your plan has ended. Please pay to continue using your workspace.\","
                + "\"code\":\"PAYMENT_REQUIRED\"}");
        return false;
    }
}