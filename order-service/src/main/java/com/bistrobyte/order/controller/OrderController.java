package com.bistrobyte.order.controller;

import com.bistrobyte.order.dto.CreateOrderRequest;
import com.bistrobyte.order.dto.OrderResponse;
import com.bistrobyte.order.dto.PublicStatsResponse;
import com.bistrobyte.order.dto.StatusUpdateRequest;
import com.bistrobyte.order.entity.OrderStatus;
import com.bistrobyte.order.security.AuthUser;
import com.bistrobyte.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Orders: full CRUD. Access rules are listed in {@link com.bistrobyte.order.security.SecurityConfig}. */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    // ── Create ────────────────────────────────────────────────────

    @PostMapping
    public ResponseEntity<OrderResponse> placeOrder(@Valid @RequestBody CreateOrderRequest request,
                                                    @AuthenticationPrincipal AuthUser me) {
        OrderResponse created = orderService.createOrder(request, me);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    // ── Read ──────────────────────────────────────────────────────

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF', 'KITCHEN')")
    public ResponseEntity<List<OrderResponse>> getAllOrders(
            @RequestParam(required = false) OrderStatus status) {
        if (status != null) {
            return ResponseEntity.ok(orderService.getOrdersByStatus(status));
        }
        return ResponseEntity.ok(orderService.getAllOrders());
    }

    @GetMapping("/kitchen")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF', 'KITCHEN')")
    public ResponseEntity<List<OrderResponse>> getKitchenOrders() {
        return ResponseEntity.ok(orderService.getKitchenOrders());
    }

    /** Public, aggregate-only numbers for the website. */
    @GetMapping("/stats")
    public ResponseEntity<PublicStatsResponse> getPublicStats() {
        return ResponseEntity.ok(orderService.getPublicStats());
    }

    @GetMapping("/my")
    public ResponseEntity<List<OrderResponse>> getMyOrders(@AuthenticationPrincipal AuthUser me) {
        return ResponseEntity.ok(orderService.getMyOrders(me));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getOrderById(@PathVariable String id, @AuthenticationPrincipal AuthUser me) {
        return ResponseEntity.ok(orderService.getOrderForUser(id, me));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<OrderResponse>> getOrdersByUserId(@PathVariable Long userId,
                                                                 @AuthenticationPrincipal AuthUser me) {
        return ResponseEntity.ok(orderService.getOrdersByUserIdForUser(userId, me));
    }

    // ── Update ────────────────────────────────────────────────────

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF', 'KITCHEN')")
    public ResponseEntity<OrderResponse> updateStatus(
            @PathVariable String id,
            @Valid @RequestBody StatusUpdateRequest request) {
        OrderResponse updated = orderService.updateOrderStatus(id, request.getStatus());
        return ResponseEntity.ok(updated);
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(@PathVariable String id, @AuthenticationPrincipal AuthUser me) {
        return ResponseEntity.ok(orderService.cancelOrder(id, me));
    }

    // ── Delete ────────────────────────────────────────────────────

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> deleteOrder(@PathVariable String id) {
        orderService.deleteOrder(id);
        return ResponseEntity.ok(Map.of("message", "Order " + id + " deleted"));
    }
}
