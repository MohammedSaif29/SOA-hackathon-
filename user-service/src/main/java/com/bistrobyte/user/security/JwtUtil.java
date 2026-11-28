package com.bistrobyte.user.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Issues and verifies JSON Web Tokens.
 *
 * <p>user-service is the only service that ISSUES tokens (at login/register). The gateway, menu-service and
 * order-service only VERIFY them with the same shared secret (HMAC-SHA), so no service has to call
 * user-service on every request.</p>
 *
 * <p>Token contents: sub = username, userId, role, iss = "bistrobyte-user-service", iat, exp.
 * A token is accepted only if the signature matches, it has not expired and the issuer is correct.</p>
 */
@Component
public class JwtUtil {

    public static final String ISSUER = "bistrobyte-user-service";

    private final SecretKey key;
    private final long expirationMs;

    public JwtUtil(
            @Value("${jwt.secret:BistroByteSuperSecretJwtKeyForRestaurantManagementSystem2026Secure256Bit}") String secret,
            @Value("${jwt.expiration-ms:86400000}") long expirationMs) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    public String generateToken(Long userId, String username, String role) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("role", role);

        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .claims(claims)
                .subject(username)
                .issuer(ISSUER)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(key)
                .compact();
    }

    /** Verifies signature, expiry and issuer. Throws {@link JwtException} if any check fails. */
    public Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .requireIssuer(ISSUER)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /** The user inside a valid token, or empty if the token is missing, tampered with, expired or foreign. */
    public Optional<AuthUser> parse(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = extractAllClaims(token);
            Number id = claims.get("userId", Number.class);
            return Optional.of(new AuthUser(
                    id != null ? id.longValue() : null,
                    claims.getSubject(),
                    claims.get("role", String.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public String extractUsername(String token) {
        return extractAllClaims(token).getSubject();
    }

    public Long extractUserId(String token) {
        Number id = extractAllClaims(token).get("userId", Number.class);
        return id != null ? id.longValue() : null;
    }

    public String extractRole(String token) {
        return extractAllClaims(token).get("role", String.class);
    }

    public boolean isTokenValid(String token) {
        return parse(token).isPresent();
    }

    public long getExpirationMs() {
        return expirationMs;
    }
}
