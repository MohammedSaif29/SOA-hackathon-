package com.bistrobyte.order.client;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Token propagation between microservices: when order-service calls menu-service through Feign, it forwards
 * the caller's own "Authorization: Bearer ..." header. menu-service then verifies the same JWT, so the
 * internal call is made on behalf of the real user instead of being trusted blindly.
 */
@Component
public class TokenRelayInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest incoming = attrs.getRequest();
            String auth = incoming.getHeader("Authorization");
            if (auth != null && auth.startsWith("Bearer ")) {
                template.header("Authorization", auth);
            }
        }
    }
}
