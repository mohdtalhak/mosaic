package com.mosaic.backend.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Allow-list for the STAFF role. A staff member can only reach the paths named here.
 * Every other /api path answers 403, including paths added in the future.
 * Other roles are never touched by this filter.
 */
@Component
public class StaffAccessFilter extends OncePerRequestFilter {

    // Staff may use these with any method (the services still limit them to their own work)
    private static final List<String> FULL_ACCESS = List.of(
            "/api/auth", "/api/jobs", "/api/appointments",
            "/api/notifications", "/api/inventory", "/api/tasks");

    // Staff may only read these (labels, modules, field definitions, own account)
    private static final List<String> READ_ONLY = List.of(
            "/api/account", "/api/workspace", "/api/custom-fields", "/api/blueprints");

    // Never for staff, even for reading
    private static final List<String> NEVER = List.of("/api/workspace/sample-data");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (isStaff() && !allowed(request)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.getWriter().write(
                    "{\"status\":403,\"error\":\"Forbidden\",\"message\":\"Your role cannot use this feature\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean isStaff() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return false;
        }
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_STAFF".equals(a.getAuthority()));
    }

    private boolean allowed(HttpServletRequest request) {
        String path = request.getRequestURI();
        String context = request.getContextPath();
        if (context != null && !context.isEmpty() && path.startsWith(context)) {
            path = path.substring(context.length());
        }
        if (!path.equals("/api") && !path.startsWith("/api/")) {
            return true;                                   // not an API path (swagger page, health, etc.)
        }
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;                                   // browser CORS pre-check
        }
        for (String never : NEVER) {
            if (matches(path, never)) {
                return false;
            }
        }
        for (String prefix : FULL_ACCESS) {
            if (matches(path, prefix)) {
                return true;
            }
        }
        boolean read = "GET".equalsIgnoreCase(request.getMethod()) || "HEAD".equalsIgnoreCase(request.getMethod());
        if (read) {
            for (String prefix : READ_ONLY) {
                if (matches(path, prefix)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean matches(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }
}