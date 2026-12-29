package com.mosaic.backend.workspace;

import com.mosaic.backend.billing.BillingGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final ModuleGuard moduleGuard;
    private final BillingGuard billingGuard;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // billing first, so an expired company gets 402 before any module check
        registry.addInterceptor(billingGuard).addPathPatterns("/api/**");
        registry.addInterceptor(moduleGuard).addPathPatterns("/api/**");
    }
}