package com.bistrobyte.order.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Load-balancing visibility: stamps every response with the instance that handled it, e.g.
 * "X-Served-By: order-service:8082". Run a second copy on another port and the header alternates
 * between them as the gateway's round-robin load balancer spreads the requests.
 * Runs first (before security) so even 401/403 responses carry it.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ServedByHeaderFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(ServedByHeaderFilter.class);

    private final String instance;

    public ServedByHeaderFilter(@Value("${spring.application.name:order-service}") String app,
                                @Value("${server.port:8083}") String port) {
        this.instance = app + ":" + port;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("X-Served-By", instance);
        if (request.getRequestURI().startsWith("/api/")) {
            log.info("{} {} -> handled by {}", request.getMethod(), request.getRequestURI(), instance);
        }
        chain.doFilter(request, response);
    }
}
