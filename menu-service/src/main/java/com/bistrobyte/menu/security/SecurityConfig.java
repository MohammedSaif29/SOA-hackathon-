package com.bistrobyte.menu.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Who may do what on the menu (role-based access control):
 * <pre>
 *  GET    /api/menu/**                 anyone (customers browse without signing in)
 *  POST   /api/menu/validate-items     any signed-in user (called by order-service with the customer's token;
 *                                      the gateway blocks it from outside)
 *  POST   /api/menu                    ADMIN, STAFF
 *  PUT    /api/menu/{id}               ADMIN, STAFF
 *  PATCH  /api/menu/{id}/availability  ADMIN, STAFF, KITCHEN  (kitchen marks dishes sold out)
 *  DELETE /api/menu/{id}               ADMIN
 * </pre>
 * No token → 401. Valid token but wrong role → 403.
 */
@Configuration
@EnableWebSecurity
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
                .requestMatchers(HttpMethod.GET, "/api/menu", "/api/menu/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/menu/validate-items").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/menu").hasAnyRole("ADMIN", "STAFF")
                .requestMatchers(HttpMethod.PUT, "/api/menu/**").hasAnyRole("ADMIN", "STAFF")
                .requestMatchers(HttpMethod.PATCH, "/api/menu/*/availability").hasAnyRole("ADMIN", "STAFF", "KITCHEN")
                .requestMatchers(HttpMethod.DELETE, "/api/menu/**").hasRole("ADMIN")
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
