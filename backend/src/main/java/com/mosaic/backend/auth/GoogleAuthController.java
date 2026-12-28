package com.mosaic.backend.auth;

import com.mosaic.backend.auth.GoogleTokenVerifier.GoogleIdentity;
import com.mosaic.backend.request.RequestRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class GoogleAuthController {

    private final GoogleTokenVerifier verifier;
    private final GoogleAuthService googleAuthService;
    private final RequestRateLimiter limiter;

    // 200 + login response   = existing account, logged in
    // 201 + login response   = new company created, logged in
    // 404 + NEEDS_REGISTRATION = no account yet and no registration data was sent
    @PostMapping("/google")
    public ResponseEntity<Object> google(@Valid @RequestBody GoogleAuthRequest req,
                                         HttpServletRequest http) {
        GoogleIdentity id = verifier.verify(req.idToken());

        Optional<LoginResponse> existing = googleAuthService.loginExisting(id);
        if (existing.isPresent()) {
            return ResponseEntity.ok(existing.get());
        }
        if (req.companyName() == null || req.companyName().isBlank()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    "status", "NEEDS_REGISTRATION",
                    "email", id.email(),
                    "name", id.name() == null ? "" : id.name()));
        }
        // 10 new companies per hour per IP
        if (!limiter.allow("greg|" + http.getRemoteAddr(), 10, 60 * 60 * 1000L)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many sign-ups. Please try again later.");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(googleAuthService.register(id, req));
    }
}