package com.bistrobyte.order.security;

import java.security.Principal;

/** The caller, rebuilt from a verified JWT on every request (no session). */
public record AuthUser(Long userId, String username, String role) implements Principal {

    @Override
    public String getName() {
        return username;
    }

    public boolean isAdmin() {
        return "ROLE_ADMIN".equals(role);
    }

    /** Admin, floor staff or kitchen. */
    public boolean isStaff() {
        return "ROLE_ADMIN".equals(role) || "ROLE_STAFF".equals(role) || "ROLE_KITCHEN".equals(role);
    }
}
