package com.mosaic.backend.team;

import com.mosaic.backend.user.Role;
import jakarta.validation.constraints.*;

public record TeamMemberRequest(
        @NotBlank String fullName,
        @Email @NotBlank String email,
        @NotBlank @Size(min = 8) String password,
        @NotNull Role role
) {}