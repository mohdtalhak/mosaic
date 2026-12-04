package com.mosaic.backend.team;

import com.mosaic.backend.common.ResourceNotFoundException;
import com.mosaic.backend.common.TenantContext;
import com.mosaic.backend.user.AppUser;
import com.mosaic.backend.user.AppUserRepository;
import com.mosaic.backend.user.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TeamService {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public List<TeamMemberResponse> list() {
        return userRepository.findByCompanyIdOrderByCreatedAtAsc(TenantContext.get())
                .stream().map(TeamMemberResponse::from).toList();
    }

    @Transactional
    public TeamMemberResponse create(TeamMemberRequest req) {
        if (req.role() == Role.OWNER) {
            throw new IllegalArgumentException("Role must be MANAGER or SALESPERSON");
        }
        if (userRepository.existsByEmail(req.email())) {
            throw new IllegalArgumentException("Email already registered");
        }
        AppUser u = new AppUser();
        u.setCompanyId(TenantContext.get());   // from the token, never from the request
        u.setFullName(req.fullName());
        u.setEmail(req.email());
        u.setPasswordHash(passwordEncoder.encode(req.password()));
        u.setRole(req.role());
        return TeamMemberResponse.from(userRepository.save(u));
    }

    @Transactional
    public TeamMemberResponse update(Long id, UpdateTeamMemberRequest req) {
        AppUser u = find(id);
        u.setFullName(req.fullName());
        if (u.getRole() != Role.OWNER) {          // the owner's role never changes
            if (req.role() == Role.OWNER) {
                throw new IllegalArgumentException("Role must be MANAGER or SALESPERSON");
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
}