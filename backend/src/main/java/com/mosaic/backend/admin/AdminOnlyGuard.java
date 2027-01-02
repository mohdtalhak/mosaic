package com.mosaic.backend.admin;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

// Workflows (all methods) and custom-field changes need the admin key. Anyone else gets a plain 404.
// A logged-in platform admin may READ (GET) workflows, but changing them still needs the admin key.
@Component
public class AdminOnlyGuard implements HandlerInterceptor {

    @Value("${mosaic.admin.key:}")
    private String adminKey;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String method = request.getMethod();
        if ("OPTIONS".equals(method)) {
            return true;
        }
        String path = request.getRequestURI();
        boolean workflows = path.equals("/api/workflows") || path.startsWith("/api/workflows/");
        boolean fieldChange = (path.equals("/api/custom-fields") || path.startsWith("/api/custom-fields/"))
                && !"GET".equals(method);
        if (!workflows && !fieldChange) {
            return true;
        }
        if ("GET".equals(method) && isPlatformAdmin()) {
            return true;
        }
        String provided = request.getHeader("X-Admin-Key");
        boolean ok = adminKey != null && !adminKey.isBlank() && provided != null
                && MessageDigest.isEqual(adminKey.getBytes(StandardCharsets.UTF_8),
                                         provided.getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            response.setStatus(404);
            return false;
        }
        return true;
    }

    private boolean isPlatformAdmin() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.isAuthenticated()
                && a.getAuthorities().stream().anyMatch(x -> "ROLE_PLATFORM_ADMIN".equals(x.getAuthority()));
    }
}