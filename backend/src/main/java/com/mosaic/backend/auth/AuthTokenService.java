package com.mosaic.backend.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

// One-time links for "verify email" and "reset password". Only a hash is stored, never the token itself.
@Service
@RequiredArgsConstructor
public class AuthTokenService {

    private static final String INVALID = "This link is invalid or has expired. Please request a new one.";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AuthTokenRepository tokens;

    // Returns the raw token (goes into the email link). A new link replaces any unused older one.
    @Transactional
    public String issue(Long userId, AuthToken.Purpose purpose, Duration ttl) {
        tokens.deleteUnused(userId, purpose);
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        AuthToken t = new AuthToken();
        t.setUserId(userId);
        t.setPurpose(purpose);
        t.setTokenHash(hash(raw));
        t.setExpiresAt(Instant.now().plus(ttl));
        tokens.save(t);
        return raw;
    }

    // Burns the token and returns the user it belongs to. Wrong, used or expired -> 400.
    @Transactional
    public Long consume(String raw, AuthToken.Purpose purpose) {
        AuthToken t = tokens.findByTokenHash(hash(raw.trim()))
                .filter(x -> x.getPurpose() == purpose)
                .orElseThrow(() -> new IllegalArgumentException(INVALID));
        if (tokens.markUsed(t.getId(), Instant.now()) == 0) {
            throw new IllegalArgumentException(INVALID);
        }
        return t.getUserId();
    }

    private static String hash(String raw) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}