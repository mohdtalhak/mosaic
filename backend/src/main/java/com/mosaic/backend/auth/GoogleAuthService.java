package com.mosaic.backend.auth;

import com.mosaic.backend.auth.GoogleTokenVerifier.GoogleIdentity;
import com.mosaic.backend.common.RegisterCompanyRequest;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GoogleAuthService {

    private final AppUserRepository userRepository;
    private final AuthService authService;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;

    // Empty means this Google email has no Mosaic account yet.
    @Transactional
    public Optional<LoginResponse> loginExisting(GoogleIdentity id) {
        Optional<AppUser> found = userRepository.findByEmailIgnoreCase(id.email());
        if (found.isEmpty()) {
            return Optional.empty();
        }
        AppUser user = found.get();
        if (!user.isActive()) {
            throw new BadCredentialsException("This account is disabled");
        }
        if (user.getGoogleSub() != null && !user.getGoogleSub().equals(id.sub())) {
            throw new BadCredentialsException("This email is linked to a different Google account");
        }
        // First Google login for an existing account: Google has proven the email, so link it
        boolean wasUnverified = !user.isEmailVerified();
        if (user.getGoogleSub() == null || wasUnverified) {
            if (wasUnverified) {
                // Someone may have registered this email with a password before its real owner ever proved it.
                // Throw that password away, so only the Google owner can get in. (Forgot password sets a new one.)
                user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
                user.setPasswordChangedAt(Instant.now());
            }
            user.setGoogleSub(id.sub());
            user.setEmailVerified(true);
            userRepository.save(user);
        }
        return Optional.of(toLogin(user));
    }

    // Creates company + owner (+ template) in one transaction, then logs the new owner in.
    @Transactional
    public LoginResponse register(GoogleIdentity id, GoogleAuthRequest req) {
        String ownerName = (id.name() == null || id.name().isBlank())
                ? id.email().substring(0, id.email().indexOf('@'))
                : id.name();
        RegisterCompanyRequest reg = new RegisterCompanyRequest(
                req.companyName().trim(), req.businessType(), ownerName, id.email(),
                UUID.randomUUID().toString(),      // nobody knows this password: Google-only login
                req.blueprintCode(), req.sampleData(), req.personalization());
        authService.registerCompanyWithGoogle(reg, id.sub());

        AppUser user = userRepository.findByEmailIgnoreCase(id.email()).orElseThrow();
        return toLogin(user);
    }

    private LoginResponse toLogin(AppUser u) {
        return new LoginResponse(jwtService.generateToken(u), u.getCompanyId(),
                u.getRole().name(), u.getFullName());
    }
}