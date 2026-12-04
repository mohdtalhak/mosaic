package com.mosaic.backend.team;

import com.mosaic.backend.user.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UpdateTeamMemberRequest(
        @NotBlank String fullName,
        @NotNull Role role
) {}