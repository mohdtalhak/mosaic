package com.mosaic.backend.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;

@Service
public class GoogleTokenVerifier {

    public record GoogleIdentity(String sub, String email, String name) {}

    private static final String TOKENINFO = "https://oauth2.googleapis.com/tokeninfo?id_token={t}";

    private final RestClient http = RestClient.create();
    private final String clientId;

    public GoogleTokenVerifier(@Value("${mosaic.google.client-id:}") String clientId) {
        this.clientId = clientId;
    }

    @SuppressWarnings("unchecked")
    public GoogleIdentity verify(String idToken) {
        if (clientId == null || clientId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Google sign-in is not configured");
        }
        Map<String, Object> claims;
        try {
            claims = http.get().uri(TOKENINFO, idToken).retrieve().body(Map.class);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().is4xxClientError()) {
                throw new BadCredentialsException("Invalid Google token");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Google could not verify the token right now");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not reach Google");
        }
        if (claims == null) {
            throw new BadCredentialsException("Invalid Google token");
        }

        // The token must be made for OUR app, by Google, and still valid
        if (!clientId.equals(str(claims.get("aud")))) {
            throw new BadCredentialsException("Invalid Google token");
        }
        String iss = str(claims.get("iss"));
        if (!"accounts.google.com".equals(iss) && !"https://accounts.google.com".equals(iss)) {
            throw new BadCredentialsException("Invalid Google token");
        }
        try {
            if (Long.parseLong(str(claims.get("exp"))) * 1000 < System.currentTimeMillis()) {
                throw new BadCredentialsException("Google token has expired");
            }
        } catch (NumberFormatException e) {
            throw new BadCredentialsException("Invalid Google token");
        }
        // Only a verified email is trusted. This is the whole point of using Google.
        if (!"true".equalsIgnoreCase(str(claims.get("email_verified")))) {
            throw new BadCredentialsException("Your Google email is not verified");
        }
        String email = str(claims.get("email"));
        String sub = str(claims.get("sub"));
        if (email == null || email.isBlank() || sub == null || sub.isBlank()) {
            throw new BadCredentialsException("Invalid Google token");
        }
        return new GoogleIdentity(sub, email.trim().toLowerCase(), str(claims.get("name")));
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }
}