package com.mosaic.backend.team;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.insights.AiRateLimiter;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import com.mosaic.backend.user.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TeamService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ROLE_MESSAGE = "Role must be MANAGER, SALESPERSON or STAFF";

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final InviteMailer inviteMailer;
    private final AiRateLimiter limiter;

    public List<TeamMemberResponse> list() {
        return userRepository.findByCompanyIdOrderByCreatedAtAsc(TenantContext.get())
                .stream().map(TeamMemberResponse::from).toList();
    }

    @Transactional
    public TeamMemberResponse create(TeamMemberRequest req) {
        if (req.role() == Role.OWNER) {
            throw new IllegalArgumentException(ROLE_MESSAGE);
        }
        Long companyId = TenantContext.get();   // from the token, never from the request
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("Email already registered");
        }
        limiter.check("invite", companyId, 20, "Too many invites this hour. Please try again later.");

        // No password given = invite only: the person signs in with Google using this email.
        // The account still gets a random password nobody knows, so password login cannot be used on it.
        boolean googleOnly = req.password() == null || req.password().isBlank();

        AppUser u = new AppUser();
        u.setCompanyId(companyId);
        u.setFullName(req.fullName().trim());
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode(googleOnly ? randomSecret() : req.password()));
        u.setRole(req.role());
        // The owner chose this person and gave them a password, so password sign-in works right away.
        // An invite-only person becomes verified when they first sign in with Google.
        u.setEmailVerified(!googleOnly);
        AppUser saved = userRepository.save(u);

        inviteMailer.sendInvite(companyId, saved.getEmail(), saved.getFullName(), saved.getRole(), googleOnly);
        return TeamMemberResponse.from(saved);
    }

    // Sends the invite email again (for example when it landed in spam or was lost)
    public void resendInvite(Long id) {
        AppUser u = find(id);
        if (u.getRole() == Role.OWNER) {
            throw new IllegalArgumentException("The owner does not need an invite");
        }
        if (!u.isActive()) {
            throw new IllegalArgumentException("This person is deactivated. Activate them first");
        }
        if (u.getGoogleSub() != null) {
            throw new IllegalArgumentException("This person has already signed in with Google");
        }
        limiter.check("invite", u.getCompanyId(), 20, "Too many invites this hour. Please try again later.");
        inviteMailer.sendInvite(u.getCompanyId(), u.getEmail(), u.getFullName(), u.getRole(), true);
    }

    @Transactional
    public TeamMemberResponse update(Long id, UpdateTeamMemberRequest req) {
        AppUser u = find(id);
        u.setFullName(req.fullName());
        if (u.getRole() != Role.OWNER) {          // the owner's role never changes
            if (req.role() == Role.OWNER) {
                throw new IllegalArgumentException(ROLE_MESSAGE);
            }
            u.setRole(req.role());
        }
        return TeamMemberResponse.from(userRepository.save(u));
    }

    @Transactional
    public TeamMemberResponse setActive(Long id, boolean active, Long currentUserId) {
        AppUser u = find(id);
        if (u.getId().equals(currentUserId)) {
            throw new IllegalArgumentException("You cannot change your own active status");
        }
        if (u.getRole() == Role.OWNER) {
            throw new IllegalArgumentException("The owner cannot be deactivated");
        }
        u.setActive(active);
        return TeamMemberResponse.from(userRepository.save(u));
    }

    private AppUser find(Long id) {
        return userRepository.findByIdAndCompanyId(id, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Team member not found"));
    }

    private static String randomSecret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}