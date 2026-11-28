package com.bistrobyte.order;

import com.bistrobyte.order.client.*;
import com.bistrobyte.order.dto.CreateOrderRequest;
import com.bistrobyte.order.dto.OrderItemRequest;
import com.bistrobyte.order.dto.OrderResponse;
import com.bistrobyte.order.entity.Channel;
import com.bistrobyte.order.entity.OrderStatus;
import com.bistrobyte.order.exception.MenuServiceUnavailableException;
import com.bistrobyte.order.exception.SoldOutItemException;
import com.bistrobyte.order.security.AuthUser;
import com.bistrobyte.order.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest
class OrderServiceTest {

    /** The seeded customer (Ananya Iyer, user id 4) owns ORD-8844; ORD-8841 belongs to someone else. */
    private static final AuthUser CUSTOMER = new AuthUser(4L, "customer", "ROLE_CUSTOMER");
    private static final AuthUser KITCHEN = new AuthUser(2L, "kitchen", "ROLE_KITCHEN");

    @Autowired
    private OrderService orderService;

    @MockBean
    private MenuServiceClient menuServiceClient;

    private void menuReturns(String code, String name, double price) {
        MenuItemDto item = new MenuItemDto(1L, code, name, "", price, "MAINS", 10, true);
        when(menuServiceClient.validateItems(any()))
                .thenReturn(new ItemValidationResponseDto(true, List.of(), List.of(), Map.of(code, item)));
    }

    @Test
    void shouldCreateOrderForTheSignedInUserUsingMenuPrices() {
        menuReturns("m5", "Old Delhi Butter Chicken", 495.0);

        // The body claims userId 1 and a price of ₹1: both must be ignored.
        CreateOrderRequest request = new CreateOrderRequest(1L, "Ananya Iyer", Channel.DINE_IN, "T-10",
                List.of(new OrderItemRequest("m5", "Butter Chicken", 2, 1.0)));

        OrderResponse response = orderService.createOrder(request, CUSTOMER);

        assertNotNull(response.getOrderId());
        assertEquals(4L, response.getUserId(), "order is linked to the user in the token");
        assertEquals(990.0, response.getTotalAmount(), "price comes from menu-service, not the client");
        assertEquals(OrderStatus.PENDING, response.getStatus());
    }

    @Test
    void shouldRejectOrderWhenItemIsSoldOut() {
        when(menuServiceClient.validateItems(any())).thenReturn(new ItemValidationResponseDto(
                false, List.of("Punjabi Samosa Chaat (m3)"), List.of(), Map.of()));

        CreateOrderRequest request = new CreateOrderRequest(null, "Bob", Channel.TAKEAWAY, null,
                List.of(new OrderItemRequest("m3", "Samosa", 1, 180.0)));

        SoldOutItemException ex = assertThrows(SoldOutItemException.class, () -> orderService.createOrder(request, CUSTOMER));
        assertTrue(ex.getMessage().contains("Samosa"));
    }

    @Test
    void shouldRefuseOrderWhenMenuServiceIsDown() {
        when(menuServiceClient.validateItems(any())).thenThrow(new RuntimeException("Connection refused"));

        CreateOrderRequest request = new CreateOrderRequest(null, "Bob", Channel.TAKEAWAY, null,
                List.of(new OrderItemRequest("m5", "Butter Chicken", 1, 1.0)));

        assertThrows(MenuServiceUnavailableException.class, () -> orderService.createOrder(request, CUSTOMER));
    }

    @Test
    void customerCanOnlySeeTheirOwnOrders() {
        assertEquals("ORD-8844", orderService.getOrderForUser("ORD-8844", CUSTOMER).getOrderId());
        assertThrows(AccessDeniedException.class, () -> orderService.getOrderForUser("ORD-8841", CUSTOMER));
        assertThrows(AccessDeniedException.class, () -> orderService.getOrdersByUserIdForUser(101L, CUSTOMER));
        // Staff can open any order.
        assertEquals("ORD-8841", orderService.getOrderForUser("ORD-8841", KITCHEN).getOrderId());
    }

    @Test
    void customerCanCancelOwnPendingOrderOnly() {
        menuReturns("m7", "Dum Biryani", 545.0);
        OrderResponse mine = orderService.createOrder(new CreateOrderRequest(null, "Ananya", Channel.TAKEAWAY, null,
                List.of(new OrderItemRequest("m7", null, 1, null))), CUSTOMER);

        assertEquals(OrderStatus.CANCELLED, orderService.cancelOrder(mine.getOrderId(), CUSTOMER).getStatus());
        // Already cancelled → no longer pending.
        assertThrows(IllegalStateException.class, () -> orderService.cancelOrder(mine.getOrderId(), CUSTOMER));
        // Someone else's order.
        assertThrows(AccessDeniedException.class, () -> orderService.cancelOrder("ORD-8841", CUSTOMER));
    }

    @Test
    void shouldUpdateOrderStatusForKitchenExecution() {
        OrderResponse updated = orderService.updateOrderStatus("ORD-8841", OrderStatus.READY);
        assertEquals(OrderStatus.READY, updated.getStatus());
    }

    @Test
    void publicStatsContainOnlyTotals() {
        var stats = orderService.getPublicStats();
        assertTrue(stats.ordersServed() > 0);
        assertFalse(stats.itemQuantities().isEmpty());
    }
}
