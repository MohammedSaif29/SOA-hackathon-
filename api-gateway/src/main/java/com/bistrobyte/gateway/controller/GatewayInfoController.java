package com.bistrobyte.gateway.controller;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.ReactiveDiscoveryClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GET /api/gateway/instances (admins only): what the gateway's load balancer can currently see in Eureka.
 * With two menu-service copies running this lists both, and requests to /api/menu alternate between them.
 */
@RestController
@RequestMapping("/api/gateway")
public class GatewayInfoController {

    private static final List<String> SERVICES = List.of("user-service", "menu-service", "order-service");

    private final ReactiveDiscoveryClient discovery;

    public GatewayInfoController(ReactiveDiscoveryClient discovery) {
        this.discovery = discovery;
    }

    @GetMapping("/instances")
    public Mono<Map<String, Object>> instances() {
        return Flux.fromIterable(SERVICES)
                .concatMap(service -> discovery.getInstances(service)
                        .map(GatewayInfoController::describe)
                        .collectList()
                        .map(list -> Map.entry(service, list)))
                .collectList()
                .map(entries -> {
                    Map<String, Object> services = new LinkedHashMap<>();
                    entries.forEach(e -> services.put(e.getKey(), e.getValue()));
                    Map<String, Object> body = new LinkedHashMap<>();
                    body.put("loadBalancer", "Spring Cloud LoadBalancer · round-robin");
                    body.put("registry", "Eureka (http://localhost:8761)");
                    body.put("services", services);
                    return body;
                });
    }

    private static Map<String, Object> describe(ServiceInstance i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("instanceId", i.getInstanceId());
        m.put("host", i.getHost());
        m.put("port", i.getPort());
        m.put("uri", i.getUri().toString());
        return m;
    }
}
