package com.mosaic.backend.auth;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.mosaic.backend.common.RegisterCompanyRequest;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register-company")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> registerCompany(@Valid @RequestBody RegisterCompanyRequest req) {
        Long companyId = authService.registerCompany(req);
        return Map.of("companyId", companyId, "message", "Company registered");
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.login(req);
    }
}