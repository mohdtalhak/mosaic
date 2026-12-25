package com.mosaic.backend.account;

import com.mosaic.backend.auth.JwtService;
import com.mosaic.backend.auth.LoginAttemptService;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginAttemptService attempts;

    // Returns a fresh token, because every older token stops working once the password changes
    @Transactional
    public String changePassword(Long userId, ChangePasswordRequest req) {
        String key = "password|" + userId;
        attempts.checkAllowed(key);

        AppUser u = userRepository.findById(userId)
                .orElseThrow(() -> new BadCredentialsException("Invalid session"));
        if (!passwordEncoder.matches(req.currentPassword(), u.getPasswordHash())) {
            attempts.recordFailure(key);
            throw new IllegalArgumentException("Current password is incorrect");
        }
        attempts.reset(key);
        if (req.currentPassword().equals(req.newPassword())) {
            throw new IllegalArgumentException("New password must be different");
        }
        u.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        u.setPasswordChangedAt(Instant.now());
        userRepository.save(u);
        return jwtService.generateToken(u);
    }
}