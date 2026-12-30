package com.mosaic.backend.team;

import com.mosaic.backend.user.Role;
import jakarta.validation.constraints.*;

public record TeamMemberRequest(
        @NotBlank String fullName,
        @Email @NotBlank String email,
        @Size(min = 8) String password,   // optional: leave it out to invite the person to sign in with Google
        @NotNull Role role
) {}