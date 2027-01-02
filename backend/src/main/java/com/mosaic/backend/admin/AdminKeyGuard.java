package com.mosaic.backend.admin;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Component
public class AdminKeyGuard {

    @Value("${mosaic.admin.key:}")
    private String adminKey;

    // Lets a request through if it carries the admin key OR comes from a logged-in platform admin.
    // 404 otherwise, so the admin area looks like it doesn't exist.
    public void check(String provided) {
        if (isPlatformAdmin()) {
            return;
        }
        if (adminKey == null || adminKey.isBlank() || provided == null
                || !MessageDigest.isEqual(adminKey.getBytes(StandardCharsets.UTF_8),
                                          provided.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private boolean isPlatformAdmin() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.isAuthenticated()
                && a.getAuthorities().stream().anyMatch(x -> "ROLE_PLATFORM_ADMIN".equals(x.getAuthority()));
    }
}