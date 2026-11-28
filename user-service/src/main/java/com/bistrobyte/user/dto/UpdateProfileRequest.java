package com.bistrobyte.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** PUT /api/users/me: a signed-in user edits their own profile. Who "me" is comes from the JWT, never the body. */
public record UpdateProfileRequest(
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email should be valid")
        String email,

        String phoneNumber
) {}
