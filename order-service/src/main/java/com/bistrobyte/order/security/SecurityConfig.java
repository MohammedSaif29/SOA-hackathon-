package com.bistrobyte.order.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Who may do what with orders. Role rules are here and on the controller (@PreAuthorize);
 * ownership rules ("customers only see their own orders") are checked in OrderService.
 * <pre>
 *  GET    /api/orders/stats          anyone (totals only, no personal data; used by the public website)
 *  POST   /api/orders                any signed-in user (the order is linked to the user in the token)
 *  GET    /api/orders/my             any signed-in user (their own orders)
 *  GET    /api/orders/{id}           the owner, or staff
 *  PATCH  /api/orders/{id}/cancel    the owner while the order is still PENDING
 *  GET    /api/orders, /kitchen      ADMIN, STAFF, KITCHEN
 *  PATCH  /api/orders/{id}/status    ADMIN, STAFF, KITCHEN
 *  DELETE /api/orders/{id}           ADMIN
 * </pre>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtFilter) {
        this.jwtFilter = jwtFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable()) // stateless JWT API: no cookies, so no CSRF risk
            .headers(h -> h.frameOptions(f -> f.disable()))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/**", "/error", "/h2-console/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/orders/stats").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/orders", "/api/orders/kitchen").hasAnyRole("ADMIN", "STAFF", "KITCHEN")
                .requestMatchers(HttpMethod.PATCH, "/api/orders/*/status").hasAnyRole("ADMIN", "STAFF", "KITCHEN")
                .requestMatchers(HttpMethod.DELETE, "/api/orders/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, e) -> json(res, HttpServletResponse.SC_UNAUTHORIZED,
                        "Authentication required. Please sign in."))
                .accessDeniedHandler((req, res, e) -> json(res, HttpServletResponse.SC_FORBIDDEN,
                        "Your role is not allowed to do this."))
            )
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    static void json(HttpServletResponse res, int status, String message) throws java.io.IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        res.getWriter().write("{\"error\":\"" + message + "\",\"status\":" + status + "}");
    }
}
