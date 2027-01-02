package com.mosaic.backend.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.http.HttpMethod;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.config.Customizer;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import com.mosaic.backend.user.AppUserRepository;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtService jwtService;
    private final AppUserRepository userRepository;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
            @Value("${mosaic.admin.emails:}") List<String> adminEmails) throws Exception {
        Set<String> platformAdmins = adminEmails.stream()
                .map(e -> e.trim().toLowerCase())
                .filter(e -> !e.isEmpty())
                .collect(Collectors.toSet());

        http
            .cors(Customizer.withDefaults())
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .requestMatchers("/error").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/blueprints", "/api/blueprints/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/blueprints/*/apply").hasRole("OWNER")
                .requestMatchers(HttpMethod.GET, "/api/team", "/api/team/**").hasAnyRole("OWNER", "MANAGER")
                .requestMatchers("/api/team", "/api/team/**").hasRole("OWNER")
                .requestMatchers(HttpMethod.GET, "/api/workflows", "/api/workflows/**").hasAnyRole("OWNER", "MANAGER")
                .requestMatchers("/api/workflows", "/api/workflows/**").hasRole("OWNER")
                .requestMatchers(HttpMethod.GET, "/api/custom-fields", "/api/custom-fields/**").authenticated()
                .requestMatchers("/api/custom-fields", "/api/custom-fields/**").hasRole("OWNER")
                .requestMatchers(HttpMethod.GET, "/api/pipeline-stages", "/api/pipeline-stages/**").authenticated()
                .requestMatchers("/api/pipeline-stages", "/api/pipeline-stages/**").hasAnyRole("OWNER", "MANAGER")
                .requestMatchers(HttpMethod.DELETE, "/api/payments/**").hasRole("OWNER")
                .requestMatchers("/api/payments", "/api/payments/**").hasAnyRole("OWNER", "MANAGER")
                .requestMatchers(HttpMethod.PUT, "/api/workspace/settings").hasRole("OWNER")
                .requestMatchers(HttpMethod.PUT, "/api/workspace/name").hasRole("OWNER")
                .requestMatchers("/api/import/**").hasAnyRole("OWNER", "MANAGER")
                .requestMatchers("/api/report/**").hasAnyRole("OWNER", "MANAGER")
                .requestMatchers("/api/ai/**", "/api/export/**").hasAnyRole("OWNER", "MANAGER")
                .requestMatchers(HttpMethod.POST, "/api/public/**").permitAll()
                // the new admin portal: only a verified platform admin (email listed in mosaic.admin.emails)
                .requestMatchers("/api/admin/portal/**").hasRole("PLATFORM_ADMIN")
                // the other admin endpoints are protected by AdminKeyGuard: the X-Admin-Key header OR a platform admin login
                .requestMatchers("/api/admin/**").permitAll()
                .requestMatchers("/api/requests", "/api/requests/**").hasRole("OWNER")
                .requestMatchers(HttpMethod.POST, "/api/billing/**").hasRole("OWNER")
                .anyRequest().authenticated()
            )
            .addFilterBefore(new JwtAuthFilter(jwtService, userRepository, platformAdmins),
                UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${mosaic.cors.allowed-origins}") List<String> origins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Admin-Key"));
        config.setMaxAge(3600L);
        config.setExposedHeaders(List.of("X-Total-Count"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}