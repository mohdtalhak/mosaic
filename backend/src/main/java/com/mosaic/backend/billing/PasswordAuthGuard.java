package com.mosaic.backend.billing;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class PasswordAuthGuard implements HandlerInterceptor {

    private final boolean enabled;

    public PasswordAuthGuard(@Value("${mosaic.auth.password-enabled:true}") boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (enabled || !"POST".equals(request.getMethod())) {
            return true;
        }
        response.setStatus(403);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"Password sign-in is turned off. Please continue with Google.\","
                + "\"code\":\"PASSWORD_LOGIN_DISABLED\"}");
        return false;
    }
}