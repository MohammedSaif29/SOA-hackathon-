package com.bistrobyte.user.security;

import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Unit tests for JWT creation and checking (JUnit 5 + AssertJ, no Spring context). */
class JwtUtilTest {

    private static final String SECRET = "BistroByteSuperSecretJwtKeyForRestaurantManagementSystem2026Secure256Bit";

    @Test
    void issuedTokenCarriesUserIdNameAndRole() {
        JwtUtil jwt = new JwtUtil(SECRET, 60_000);
        String token = jwt.generateToken(42L, "chef_ravi", "ROLE_KITCHEN");

        assertThat(jwt.isTokenValid(token)).isTrue();
        assertThat(jwt.extractUsername(token)).isEqualTo("chef_ravi");
        assertThat(jwt.extractUserId(token)).isEqualTo(42L);
        assertThat(jwt.extractRole(token)).isEqualTo("ROLE_KITCHEN");
        assertThat(jwt.parse(token)).get().satisfies(user -> {
            assertThat(user.isStaff()).isTrue();
            assertThat(user.isAdmin()).isFalse();
        });
    }

    @Test
    void expiredTokenIsRefused() {
        JwtUtil jwt = new JwtUtil(SECRET, -1_000);
        String token = jwt.generateToken(1L, "admin", "ROLE_ADMIN");

        assertThat(jwt.isTokenValid(token)).isFalse();
        assertThatThrownBy(() -> jwt.extractAllClaims(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void tokenSignedWithAnotherSecretIsRefused() {
        String forged = new JwtUtil("an-attacker-chosen-secret-that-is-long-enough-for-hmac-sha-256", 60_000)
                .generateToken(1L, "admin", "ROLE_ADMIN");

        assertThat(new JwtUtil(SECRET, 60_000).isTokenValid(forged)).isFalse();
    }

    @Test
    void tamperedTokenIsRefused() {
        JwtUtil jwt = new JwtUtil(SECRET, 60_000);
        String token = jwt.generateToken(4L, "customer", "ROLE_CUSTOMER");
        char last = token.charAt(token.length() - 2);
        String tampered = token.substring(0, token.length() - 2) + (last == 'A' ? 'B' : 'A') + token.charAt(token.length() - 1);

        assertThat(jwt.isTokenValid(tampered)).isFalse();
    }

    @Test
    void missingOrGarbageTokenIsNotAUser() {
        JwtUtil jwt = new JwtUtil(SECRET, 60_000);
        assertThat(jwt.parse(null)).isEmpty();
        assertThat(jwt.parse("  ")).isEmpty();
        assertThat(jwt.parse("not.a.jwt")).isEmpty();
    }
}
