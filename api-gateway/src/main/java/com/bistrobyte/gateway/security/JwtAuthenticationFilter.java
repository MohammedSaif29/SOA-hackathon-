package com.bistrobyte.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * First line of defence: every request through the gateway is checked here before it is routed.
 *
 * <ol>
 *   <li>Public endpoints (login, register, browsing the menu, public stats) pass without a token.</li>
 *   <li>Internal endpoints (menu-service's /validate-items, used only by order-service) are blocked from outside.</li>
 *   <li>Everything else needs "Authorization: Bearer &lt;JWT&gt;": the signature, expiry and issuer are verified.
 *       Bad or missing token → 401 here, so the request never reaches a service.</li>
 *   <li>The verified identity is forwarded as X-User-Id / X-User-Name / X-User-Role headers (any such headers
 *       sent by the client are removed first, so they can't be forged).</li>
 * </ol>
 * The services verify the token again themselves (defence in depth), so going around the gateway doesn't help.
 */
@Component
public class JwtAuthenticationFilter implements WebFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    public static final String ISSUER = "bistrobyte-user-service";

    private final SecretKey key;

    public JwtAuthenticationFilter(
            @Value("${jwt.secret:BistroByteSuperSecretJwtKeyForRestaurantManagementSystem2026Secure256Bit}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public int getOrder() {
        return -200; // before routing and before the logging filter
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        HttpMethod method = request.getMethod();

        // Never trust identity headers coming from the outside world.
        ServerHttpRequest.Builder cleaned = request.mutate().headers(h -> {
            h.remove("X-User-Id");
            h.remove("X-User-Name");
            h.remove("X-User-Role");
        });

        if (!path.startsWith("/api/") || HttpMethod.OPTIONS.equals(method)) {
            return chain.filter(exchange.mutate().request(cleaned.build()).build());
        }
        if (isInternalOnly(path)) {
            return reject(exchange, HttpStatus.FORBIDDEN, "This endpoint is internal (service-to-service only).");
        }
        if (isPublic(method, path)) {
            return chain.filter(exchange.mutate().request(cleaned.build()).build());
        }

        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, "Missing token. Sign in and send 'Authorization: Bearer <token>'.");
        }

        Claims claims;
        try {
            claims = Jwts.parser().verifyWith(key).requireIssuer(ISSUER).build()
                    .parseSignedClaims(header.substring(7)).getPayload();
        } catch (io.jsonwebtoken.ExpiredJwtException e) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, "Token expired. Please sign in again.");
        } catch (JwtException | IllegalArgumentException e) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, "Invalid token.");
        }

        String role = claims.get("role", String.class);
        Number userId = claims.get("userId", Number.class);

        // Gateway-owned admin endpoints (e.g. /api/gateway/instances) are checked right here.
        if (path.startsWith("/api/gateway/") && !"ROLE_ADMIN".equals(role)) {
            return reject(exchange, HttpStatus.FORBIDDEN, "Admins only.");
        }

        log.info("JWT ok: {} {} user={} role={}", method, path, claims.getSubject(), role);
        ServerHttpRequest authenticated = cleaned
                .header("X-User-Id", userId != null ? String.valueOf(userId.longValue()) : "")
                .header("X-User-Name", claims.getSubject())
                .header("X-User-Role", role != null ? role : "")
                .build();
        return chain.filter(exchange.mutate().request(authenticated).build());
    }

    static boolean isPublic(HttpMethod method, String path) {
        if (HttpMethod.POST.equals(method) && (path.equals("/api/auth/login") || path.equals("/api/auth/register"))) {
            return true;
        }
        if (HttpMethod.GET.equals(method)) {
            return path.equals("/api/auth/validate")
                    || path.equals("/api/menu") || path.startsWith("/api/menu/")
                    || path.equals("/api/orders/stats");
        }
        return false;
    }

    static boolean isInternalOnly(String path) {
        return path.startsWith("/api/menu/validate-items");
    }

    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status, String message) {
        log.warn("Rejected {} {} → {} ({})", exchange.getRequest().getMethod(), exchange.getRequest().getURI().getPath(),
                status.value(), message);
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        if (status == HttpStatus.UNAUTHORIZED) {
            response.getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        String body = "{\"error\":\"" + message.replace("\"", "'") + "\",\"status\":" + status.value() + ",\"source\":\"api-gateway\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }
}
