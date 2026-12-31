package com.mosaic.backend.workspace;

import com.mosaic.backend.common.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;

@Component
@RequiredArgsConstructor
public class ModuleGuard implements HandlerInterceptor {

    // Staff (mechanics, technicians...) get tasks, stock, their own jobs and their own appointments.
    // Everything below is closed to them.
    private static final List<String> CLOSED_TO_STAFF = List.of(
            "/api/leads", "/api/customers", "/api/payments", "/api/dashboard",
            "/api/team", "/api/ai", "/api/export", "/api/import", "/api/report", "/api/billing",
            "/api/renewals");

    private final WorkspaceService workspaceService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        Long companyId = TenantContext.get();
        if (companyId == null) {
            return true;                         // not logged in, so security handles it
        }
        String path = request.getRequestURI();

        if (isStaff() && CLOSED_TO_STAFF.stream().anyMatch(p -> isUnder(path, p))) {
            return deny(response, "Your role cannot open this section");
        }

        String module = moduleFor(path);
        if (module == null || workspaceService.isEnabled(companyId, module)) {
            return true;
        }
        return deny(response, "The " + module.toLowerCase() + " module is switched off for this workspace");
    }

    private boolean deny(HttpServletResponse response, String message) throws Exception {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
        return false;
    }

    private boolean isStaff() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"));
    }

    private String moduleFor(String path) {
        if (isUnder(path, "/api/leads")) return "LEADS";
        if (isUnder(path, "/api/customers")) return "CUSTOMERS";
        if (isUnder(path, "/api/tasks")) return "TASKS";
        if (isUnder(path, "/api/payments")) return "PAYMENTS";
        if (isUnder(path, "/api/inventory")) return "INVENTORY";
        if (isUnder(path, "/api/jobs")) return "JOBS";
        if (isUnder(path, "/api/appointments")) return "APPOINTMENTS";
        if (isUnder(path, "/api/renewals")) return "RENEWALS";
        return null;
    }

    private boolean isUnder(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }
}