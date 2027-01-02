package com.mosaic.backend.auth;

import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;

@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final AppUserRepository userRepository;
    private final Set<String> adminEmails;     // lower-case emails of platform admins (mosaic.admin.emails)

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        try {
            if (header != null && header.startsWith("Bearer ")) {
                Claims claims = jwtService.parse(header.substring(7));
                Long userId = Long.valueOf(claims.getSubject());
                Long tokenCompanyId = ((Number) claims.get("companyId")).longValue();

                // The token only says who the user claims to be. The database decides if that is still true.
                AppUser user = userRepository.findById(userId).orElse(null);
                if (isStillValid(user, tokenCompanyId, claims)) {
                    TenantContext.set(user.getCompanyId());
                    List<GrantedAuthority> authorities = new ArrayList<>();
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
                    if (isPlatformAdmin(user)) {
                        authorities.add(new SimpleGrantedAuthority("ROLE_PLATFORM_ADMIN"));
                    }
                    var auth = new UsernamePasswordAuthenticationToken(user.getId(), null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
        } catch (RuntimeException e) {
            SecurityContextHolder.clearContext();   // any bad token means "not logged in"
        }

        try {
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    // A platform admin must have a VERIFIED email that is on the admin list
    private boolean isPlatformAdmin(AppUser user) {
        return user.isEmailVerified()
                && user.getEmail() != null
                && adminEmails.contains(user.getEmail().trim().toLowerCase());
    }

    private boolean isStillValid(AppUser user, Long tokenCompanyId, Claims claims) {
        if (user == null || !user.isActive() || !user.getCompanyId().equals(tokenCompanyId)) {
            return false;
        }
        Instant changedAt = user.getPasswordChangedAt();
        if (changedAt == null) {
            return true;
        }
        Date issuedAt = claims.getIssuedAt();      // tokens are stamped in whole seconds
        return issuedAt != null && !issuedAt.toInstant().isBefore(changedAt.truncatedTo(ChronoUnit.SECONDS));
    }
}