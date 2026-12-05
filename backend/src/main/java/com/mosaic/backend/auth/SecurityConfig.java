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

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtService jwtService;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/error").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/blueprints", "/api/blueprints/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/blueprints/*/apply").hasRole("OWNER")
                .requestMatchers(HttpMethod.GET, "/api/team", "/api/team/**").hasAnyRole("OWNER", "MANAGER")
                .requestMatchers("/api/team", "/api/team/**").hasRole("OWNER")
                .requestMatchers(HttpMethod.GET, "/api/custom-fields", "/api/custom-fields/**").authenticated()
                .requestMatchers("/api/custom-fields", "/api/custom-fields/**").hasRole("OWNER")
                .requestMatchers(HttpMethod.DELETE, "/api/payments/**").hasRole("OWNER")
                .requestMatchers("/api/payments", "/api/payments/**").hasAnyRole("OWNER", "MANAGER")
                .anyRequest().authenticated()
            )
            .addFilterBefore(new JwtAuthFilter(jwtService),
                UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}