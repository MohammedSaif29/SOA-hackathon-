package com.bistrobyte.user.dto;

import com.bistrobyte.user.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** PUT /api/users/{id} (admin only): change someone's details or role. The username never changes. */
public record UpdateUserRequest(
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email should be valid")
        String email,

        String phoneNumber,

        @NotNull(message = "Role is required")
        Role role
) {}
