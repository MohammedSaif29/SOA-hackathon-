package com.bistrobyte.gateway.security;



import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit tests for the gateway's JWT check (no Spring context, no network). */
class JwtAuthenticationFilterTest {

    private static final String SECRET = "BistroByteSuperSecretJwtKeyForRestaurantManagementSystem2026Secure256Bit";

    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(SECRET);

    /** Captures the request that was passed on to routing, if any. */
    private final AtomicReference<ServerHttpRequest> forwarded = new AtomicReference<>();
    private final WebFilterChain chain = exchange -> {
        forwarded.set(exchange.getRequest());
        return Mono.empty();
    };

    private static String token(String role, String secret, long validForMs) {
        return "Bearer " + Jwts.builder().subject("user").claim("userId", 7).claim("role", role)
                .issuer(JwtAuthenticationFilter.ISSUER)
                .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + validForMs))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();
    }

    private ServerWebExchange run(MockServerHttpRequest request) {
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        filter.filter(exchange, chain).block();
        return exchange;
    }

    private static String body(ServerWebExchange exchange) {
        return ((MockServerWebExchange) exchange).getResponse().getBodyAsString().block();
    }

    @Test
    void publicEndpointsNeedNoToken() {
        assertThat(JwtAuthenticationFilter.isPublic(HttpMethod.POST, "/api/auth/login")).isTrue();
        assertThat(JwtAuthenticationFilter.isPublic(HttpMethod.POST, "/api/auth/register")).isTrue();
        assertThat(JwtAuthenticationFilter.isPublic(HttpMethod.GET, "/api/menu")).isTrue();
        assertThat(JwtAuthenticationFilter.isPublic(HttpMethod.GET, "/api/menu/m5")).isTrue();

        assertThat(JwtAuthenticationFilter.isPublic(HttpMethod.POST, "/api/menu")).isFalse();
        assertThat(JwtAuthenticationFilter.isPublic(HttpMethod.GET, "/api/orders/my")).isFalse();
        assertThat(JwtAuthenticationFilter.isPublic(HttpMethod.GET, "/api/users")).isFalse();
    }

    @Test
    void missingTokenIsRejectedWith401BeforeRouting() {
        ServerWebExchange exchange = run(MockServerHttpRequest.get("/api/orders/my").build());

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange.getResponse().getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
        assertThat(body(exchange)).contains("\"source\":\"api-gateway\"", "\"status\":401");
        assertThat(forwarded.get()).isNull();
    }

    @Test
    void expiredAndForgedTokensAreRejected() {
        ServerWebExchange expired = run(MockServerHttpRequest.get("/api/orders/my")
                .header(HttpHeaders.AUTHORIZATION, token("ROLE_CUSTOMER", SECRET, -1_000)).build());
        assertThat(expired.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(body(expired)).contains("Token expired");

        ServerWebExchange forged = run(MockServerHttpRequest.get("/api/orders/my")
                .header(HttpHeaders.AUTHORIZATION,
                        token("ROLE_ADMIN", "an-attacker-chosen-secret-that-is-at-least-64-bytes-long-xxxxxxxxxxxx", 60_000))
                .build());
        assertThat(forged.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(body(forged)).contains("Invalid token");
        assertThat(forwarded.get()).isNull();
    }

    @Test
    void validTokenIsForwardedWithTrustedIdentityHeaders() {
        run(MockServerHttpRequest.get("/api/orders/my")
                .header(HttpHeaders.AUTHORIZATION, token("ROLE_CUSTOMER", SECRET, 60_000))
                .header("X-User-Role", "ROLE_ADMIN") // forged by the client: must be replaced
                .build());

        assertThat(forwarded.get()).isNotNull();
        HttpHeaders headers = forwarded.get().getHeaders();
        assertThat(headers.get("X-User-Role")).containsExactly("ROLE_CUSTOMER");
        assertThat(headers.getFirst("X-User-Id")).isEqualTo("7");
        assertThat(headers.getFirst("X-User-Name")).isEqualTo("user");
    }

    @Test
    void internalEndpointIsBlockedFromOutside() {
        ServerWebExchange exchange = run(MockServerHttpRequest.post("/api/menu/validate-items")
                .header(HttpHeaders.AUTHORIZATION, token("ROLE_ADMIN", SECRET, 60_000)).build());

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(forwarded.get()).isNull();
    }

    @Test
    void gatewayAdminEndpointsNeedTheAdminRole() {
        ServerWebExchange customer = run(MockServerHttpRequest.get("/api/gateway/instances")
                .header(HttpHeaders.AUTHORIZATION, token("ROLE_CUSTOMER", SECRET, 60_000)).build());
        assertThat(customer.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        run(MockServerHttpRequest.get("/api/gateway/instances")
                .header(HttpHeaders.AUTHORIZATION, token("ROLE_ADMIN", SECRET, 60_000)).build());
        assertThat(forwarded.get()).isNotNull();
    }

    @Test
    void preflightRequestsPassThrough() {
        run(MockServerHttpRequest.options("/api/orders").build());
        assertThat(forwarded.get()).isNotNull();
    }
}
