package com.mosaic.backend.workspace;

import com.mosaic.backend.billing.BillingGuard;
import com.mosaic.backend.billing.PasswordAuthGuard;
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

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // password sign-in switch (only the two password endpoints)
        registry.addInterceptor(passwordAuthGuard)
                .addPathPatterns("/api/auth/login", "/api/auth/register-company");
        // billing first, so an expired company gets 402 before any module check
        registry.addInterceptor(billingGuard).addPathPatterns("/api/**");
        registry.addInterceptor(moduleGuard).addPathPatterns("/api/**");
    }
}