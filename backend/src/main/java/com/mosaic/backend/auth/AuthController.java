package com.mosaic.backend.auth;

import com.mosaic.backend.common.RegisterCompanyRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final LoginAttemptService attempts;

    @PostMapping("/register-company")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> registerCompany(@Valid @RequestBody RegisterCompanyRequest req) {
        Long companyId = authService.registerCompany(req);
        return Map.of("companyId", companyId, "message", "Company registered");
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        String key = http.getRemoteAddr() + "|" + req.email().trim().toLowerCase();
        attempts.checkAllowed(key);
        try {
            LoginResponse response = authService.login(req);
            attempts.reset(key);
            return response;
        } catch (BadCredentialsException e) {
            attempts.recordFailure(key);
            throw e;
        }
    }
}