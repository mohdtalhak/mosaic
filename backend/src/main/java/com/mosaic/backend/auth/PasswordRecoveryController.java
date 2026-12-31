package com.mosaic.backend.auth;

import com.mosaic.backend.request.RequestRateLimiter;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class PasswordRecoveryController {

    private static final long HOUR = 60 * 60 * 1000L;
    private static final String INVALID = "This link is invalid or has expired. Please request a new one.";
    private static final Map<String, String> GENERIC =
            Map.of("message", "If that email is registered, we have sent you a link. Please check your inbox.");

    private final AppUserRepository users;
    private final AuthTokenService tokens;
    private final AuthMailService mail;
    private final RequestRateLimiter limiter;
    private final PasswordEncoder passwordEncoder;

    public record ForgotRequest(@NotBlank @Email @Size(max = 254) String email) {}

    public record ResetRequest(@NotBlank @Size(max = 200) String token,
                               @NotBlank @Size(min = 8, max = 72) String newPassword) {}

    public record TokenRequest(@NotBlank @Size(max = 200) String token) {}

    // Always the same answer, so nobody can find out which emails are registered
    @PostMapping("/forgot-password")
    public Map<String, String> forgotPassword(@Valid @RequestBody ForgotRequest req, HttpServletRequest http) {
        guardIp("forgot", http, 10);
        String email = req.email().trim().toLowerCase();
        if (limiter.allow("forgot-email|" + email, 3, HOUR)) {
            users.findByEmailIgnoreCase(email).filter(AppUser::isActive).ifPresent(u -> {
                try {
                    mail.sendPasswordReset(u);
                } catch (RuntimeException e) {
                    log.warn("Could not start password reset: {}", e.getMessage());
                }
            });
        }
        return GENERIC;
    }

    @PostMapping("/reset-password")
    @Transactional
    public Map<String, String> resetPassword(@Valid @RequestBody ResetRequest req, HttpServletRequest http) {
        guardIp("reset", http, 20);
        Long userId = tokens.consume(req.token(), AuthToken.Purpose.RESET_PASSWORD);
        AppUser user = users.findById(userId).filter(AppUser::isActive)
                .orElseThrow(() -> new IllegalArgumentException(INVALID));
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        user.setPasswordChangedAt(Instant.now());   // every older login token stops working
        user.setEmailVerified(true);                // they just proved they own this mailbox
        users.save(user);
        return Map.of("message", "Your password has been changed. You can now sign in.");
    }

    @PostMapping("/verify-email")
    @Transactional
    public Map<String, String> verifyEmail(@Valid @RequestBody TokenRequest req, HttpServletRequest http) {
        guardIp("verify", http, 30);
        Long userId = tokens.consume(req.token(), AuthToken.Purpose.VERIFY_EMAIL);
        AppUser user = users.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(INVALID));
        user.setEmailVerified(true);
        users.save(user);
        return Map.of("message", "Email verified. You can now sign in.");
    }

    @PostMapping("/resend-verification")
    public Map<String, String> resendVerification(@Valid @RequestBody ForgotRequest req, HttpServletRequest http) {
        guardIp("resend", http, 10);
        String email = req.email().trim().toLowerCase();
        if (limiter.allow("resend-email|" + email, 3, HOUR)) {
            users.findByEmailIgnoreCase(email)
                    .filter(AppUser::isActive)
                    .filter(u -> !u.isEmailVerified())
                    .ifPresent(u -> {
                        try {
                            mail.sendVerification(u);
                        } catch (RuntimeException e) {
                            log.warn("Could not resend verification: {}", e.getMessage());
                        }
                    });
        }
        return GENERIC;
    }

    private void guardIp(String name, HttpServletRequest http, int maxPerHour) {
        if (!limiter.allow(name + "|" + http.getRemoteAddr(), maxPerHour, HOUR)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many attempts. Please try again later.");
        }
    }
}