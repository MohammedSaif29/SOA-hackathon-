package com.bistrobyte.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class LoggingFilter implements GlobalFilter, Ordered {

    private static final Logger logger = LoggerFactory.getLogger(LoggingFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        String method = exchange.getRequest().getMethod().name();
        long startTime = System.currentTimeMillis();

        logger.info("[GATEWAY INCOMING] Method: {} | Path: {} | Client: {}", 
                method, path, exchange.getRequest().getRemoteAddress());

        return chain.filter(exchange).then(Mono.fromRunnable(() -> {
            long duration = System.currentTimeMillis() - startTime;
            int statusCode = exchange.getResponse().getStatusCode() != null 
                    ? exchange.getResponse().getStatusCode().value() 
                    : 200;
            // After load balancing, this attribute holds the concrete instance that was chosen (host:port).
            java.net.URI routedTo = exchange.getAttribute(
                    org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_REQUEST_URL_ATTR);
            logger.info("[GATEWAY OUTGOING] Method: {} | Path: {} | Status: {} | Latency: {}ms | Routed to: {}",
                    method, path, statusCode, duration,
                    routedTo != null ? routedTo.getHost() + ":" + routedTo.getPort() : "-");
        }));
    }

    @Override
    public int getOrder() {
        return -1; // High priority in filter chain
    }
}
