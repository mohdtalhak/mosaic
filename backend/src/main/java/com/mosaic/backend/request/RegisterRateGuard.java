package com.mosaic.backend.request;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

// Max 10 password sign-ups per hour per IP (the Google sign-up has its own limit)
@Component
@RequiredArgsConstructor
public class RegisterRateGuard implements HandlerInterceptor {

    private final RequestRateLimiter limiter;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (!"POST".equals(request.getMethod())) {
            return true;
        }
        if (!limiter.allow("reg|" + request.getRemoteAddr(), 10, 60 * 60 * 1000L)) {
            response.setStatus(429);
            response.setHeader("Retry-After", "3600");
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Too many sign-ups from this address. Please try again later.\"}");
            return false;
        }
        return true;
    }
}