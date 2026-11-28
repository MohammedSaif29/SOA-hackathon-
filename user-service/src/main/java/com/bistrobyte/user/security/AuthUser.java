package com.bistrobyte.user.security;

import java.security.Principal;

/**
 * The signed-in user, rebuilt from a verified JWT on every request (no server-side session).
 * Controllers receive it with {@code @AuthenticationPrincipal AuthUser me}.
 */
public record AuthUser(Long userId, String username, String role) implements Principal {

    @Override
    public String getName() {
        return username;
    }

    public boolean isAdmin() {
        return "ROLE_ADMIN".equals(role);
    }

    /** Admin, floor staff or kitchen: anyone who works at the restaurant. */
    public boolean isStaff() {
        return "ROLE_ADMIN".equals(role) || "ROLE_STAFF".equals(role) || "ROLE_KITCHEN".equals(role);
    }
}
