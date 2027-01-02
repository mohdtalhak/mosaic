package com.mosaic.backend.workspace;

import com.mosaic.backend.admin.AdminOnlyGuard;
import com.mosaic.backend.billing.BillingGuard;
import com.mosaic.backend.billing.PasswordAuthGuard;
import com.mosaic.backend.request.RegisterRateGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final ModuleGuard moduleGuard;
    private final BillingGuard billingGuard;
    private final PasswordAuthGuard passwordAuthGuard;
    private final RegisterRateGuard registerRateGuard;
    private final AdminOnlyGuard adminOnlyGuard;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // password sign-in switch (only the two password endpoints)
        registry.addInterceptor(passwordAuthGuard)
                .addPathPatterns("/api/auth/login", "/api/auth/register-company");
        // limit for password sign-ups
        registry.addInterceptor(registerRateGuard).addPathPatterns("/api/auth/register-company");
        // workflows and field changes: admin key only
        registry.addInterceptor(adminOnlyGuard).addPathPatterns(
                "/api/workflows", "/api/workflows/**", "/api/custom-fields", "/api/custom-fields/**");
        // billing first, so an expired company gets 402 before any module check.
        // The admin portal is not a workspace, so it skips both checks.
        registry.addInterceptor(billingGuard).addPathPatterns("/api/**").excludePathPatterns("/api/admin/**");
        registry.addInterceptor(moduleGuard).addPathPatterns("/api/**").excludePathPatterns("/api/admin/**");
    }
}