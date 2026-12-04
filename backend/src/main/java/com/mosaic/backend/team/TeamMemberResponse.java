package com.mosaic.backend.team;

import com.mosaic.backend.user.AppUser;

public record TeamMemberResponse(Long id, String fullName, String email, String role, boolean active) {

    public static TeamMemberResponse from(AppUser u) {
        return new TeamMemberResponse(u.getId(), u.getFullName(), u.getEmail(),
                u.getRole().name(), u.isActive());
    }
}