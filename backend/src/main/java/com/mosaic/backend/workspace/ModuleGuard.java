package com.mosaic.backend.workspace;

import com.mosaic.backend.common.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class ModuleGuard implements HandlerInterceptor {

    private final WorkspaceService workspaceService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        Long companyId = TenantContext.get();
        if (companyId == null) {
            return true;                         // not logged in, so security handles it
        }
        String module = moduleFor(request.getRequestURI());
        if (module == null || workspaceService.isEnabled(companyId, module)) {
            return true;
        }
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"The " + module.toLowerCase()
                + " module is switched off for this workspace\"}");
        return false;
    }

    private String moduleFor(String path) {
        if (isUnder(path, "/api/leads")) return "LEADS";
        if (isUnder(path, "/api/customers")) return "CUSTOMERS";
        if (isUnder(path, "/api/tasks")) return "TASKS";
        if (isUnder(path, "/api/payments")) return "PAYMENTS";
        return null;
    }

    private boolean isUnder(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }
}