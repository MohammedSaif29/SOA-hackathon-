package com.bistrobyte.order.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Verifies tokens issued by user-service with the shared secret. This service never issues tokens and never
 * calls user-service to check them: the signature alone proves the token is genuine and unmodified.
 */
@Component
public class JwtVerifier {

    public static final String ISSUER = "bistrobyte-user-service";

    private final SecretKey key;

    public JwtVerifier(@Value("${jwt.secret:BistroByteSuperSecretJwtKeyForRestaurantManagementSystem2026Secure256Bit}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /** The user inside the token, or empty if it is missing, tampered with, expired or from another issuer. */
    public Optional<AuthUser> verify(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser().verifyWith(key).requireIssuer(ISSUER).build()
                    .parseSignedClaims(token).getPayload();
            Number id = claims.get("userId", Number.class);
            return Optional.of(new AuthUser(id != null ? id.longValue() : null, claims.getSubject(),
                    claims.get("role", String.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
