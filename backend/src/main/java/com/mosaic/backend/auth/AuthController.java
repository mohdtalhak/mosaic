package com.mosaic.backend.auth;

import com.mosaic.backend.common.RegisterCompanyRequest;
import com.mosaic.backend.user.AppUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final LoginAttemptService attempts;
    private final AppUserRepository userRepository;
    private final AuthMailService mail;

    @PostMapping("/register-company")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> registerCompany(@Valid @RequestBody RegisterCompanyRequest req) {
        Long companyId = authService.registerCompany(req);
        boolean verify = authService.isEmailVerificationRequired();
        if (verify) {
            // Sent after the company is saved, so the link never points at an account that was rolled back
            try {
                userRepository.findByEmailIgnoreCase(req.email().trim()).ifPresent(mail::sendVerification);
            } catch (RuntimeException e) {
                log.warn("Could not send verification email: {}", e.getMessage());
            }
        }
        return Map.of(
                "companyId", companyId,
                "emailVerificationRequired", verify,
                "message", verify
                        ? "Company registered. Please check your email to verify your account."
                        : "Company registered");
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

    @ExceptionHandler(EmailNotVerifiedException.class)
    public ResponseEntity<Map<String, Object>> emailNotVerified(EmailNotVerifiedException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                "status", 403,
                "error", "Forbidden",
                "code", "EMAIL_NOT_VERIFIED",
                "message", "Please verify your email first. Check your inbox, or ask for a new link."));
    }
}