package com.bistrobyte.order.service;

import com.bistrobyte.order.client.ItemValidationResponseDto;
import com.bistrobyte.order.client.MenuItemDto;
import com.bistrobyte.order.client.MenuServiceClient;
import com.bistrobyte.order.dto.CreateOrderRequest;
import com.bistrobyte.order.dto.OrderItemRequest;
import com.bistrobyte.order.dto.OrderResponse;
import com.bistrobyte.order.entity.Channel;
import com.bistrobyte.order.entity.Order;
import com.bistrobyte.order.entity.OrderStatus;
import com.bistrobyte.order.exception.MenuServiceUnavailableException;
import com.bistrobyte.order.exception.SoldOutItemException;
import com.bistrobyte.order.repository.OrderRepository;
import com.bistrobyte.order.security.AuthUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the order rules: JUnit 5 + Mockito + AssertJ, no Spring context and no database.
 * The repository and the Feign client to menu-service are mocks, so only OrderService's own logic is tested.
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceUnitTest {

    private static final AuthUser CUSTOMER = new AuthUser(4L, "customer", "ROLE_CUSTOMER");

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private MenuServiceClient menuServiceClient;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, menuServiceClient);
    }

    private static CreateOrderRequest takeaway(String itemId, int quantity) {
        return new CreateOrderRequest(null, "Ananya", Channel.TAKEAWAY, null,
                List.of(new OrderItemRequest(itemId, "client name", quantity, 1.0)));
    }

    private void menuSays(String code, String name, double price) {
        MenuItemDto dish = new MenuItemDto(5L, code, name, "", price, "MAINS", 20, true);
        when(menuServiceClient.validateItems(any()))
                .thenReturn(new ItemValidationResponseDto(true, List.of(), List.of(), Map.of(code, dish)));
    }

    @Test
    void orderIsPricedByMenuServiceAndLinkedToTheTokenUser() {
        menuSays("m5", "Murgh Makhani", 425.0);
        when(orderRepository.existsById(any())).thenReturn(false);
        when(orderRepository.save(any(Order.class))).thenAnswer(call -> call.getArgument(0));

        OrderResponse order = orderService.createOrder(takeaway("m5", 2), CUSTOMER);

        assertThat(order.getTotalAmount()).as("2 x 425 from menu-service, not the client's price").isEqualTo(850.0);
        assertThat(order.getUserId()).isEqualTo(4L);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getItems()).singleElement()
                .satisfies(line -> assertThat(line.getName()).isEqualTo("Murgh Makhani"));
    }

    @Test
    void soldOutDishRejectsTheWholeOrderAndNothingIsSaved() {
        when(menuServiceClient.validateItems(any())).thenReturn(new ItemValidationResponseDto(
                false, List.of("Punjabi Samosa Chaat (m3)"), List.of(), Map.of()));

        assertThatThrownBy(() -> orderService.createOrder(takeaway("m3", 1), CUSTOMER))
                .isInstanceOf(SoldOutItemException.class)
                .hasMessageContaining("Punjabi Samosa Chaat");
        verify(orderRepository, never()).save(any());
    }

    @Test
    void unknownDishIsRejected() {
        when(menuServiceClient.validateItems(any())).thenReturn(new ItemValidationResponseDto(
                false, List.of(), List.of("x99"), Map.of()));

        assertThatThrownBy(() -> orderService.createOrder(takeaway("x99", 1), CUSTOMER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("x99");
    }

    @Test
    void menuServiceDownMeansTheOrderIsRefusedNotGuessed() {
        when(menuServiceClient.validateItems(any())).thenThrow(new RuntimeException("Connection refused"));

        assertThatThrownBy(() -> orderService.createOrder(takeaway("m5", 1), CUSTOMER))
                .isInstanceOf(MenuServiceUnavailableException.class);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void dineInWithoutATableIsRejectedBeforeCallingMenuService() {
        CreateOrderRequest dineIn = new CreateOrderRequest(null, "Ananya", Channel.DINE_IN, " ",
                List.of(new OrderItemRequest("m5", null, 1, null)));

        assertThatThrownBy(() -> orderService.createOrder(dineIn, CUSTOMER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Table number");
        verifyNoInteractions(menuServiceClient);
    }

    @Test
    void customerCannotOpenSomeoneElsesOrder() {
        Order someoneElses = new Order("ORD-1", 101L, "Rohan", Channel.DINE_IN, "T-1", 100.0,
                OrderStatus.PENDING, LocalDateTime.now());
        when(orderRepository.findById("ORD-1")).thenReturn(Optional.of(someoneElses));

        assertThatThrownBy(() -> orderService.getOrderForUser("ORD-1", CUSTOMER))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void onlyPendingOrdersCanBeCancelled() {
        Order cooking = new Order("ORD-2", 4L, "Ananya", Channel.TAKEAWAY, null, 100.0,
                OrderStatus.PREPARING, LocalDateTime.now());
        when(orderRepository.findById("ORD-2")).thenReturn(Optional.of(cooking));

        assertThatThrownBy(() -> orderService.cancelOrder("ORD-2", CUSTOMER))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("pending");
        verify(orderRepository, never()).save(any());
    }

    @Test
    void ownPendingOrderCanBeCancelled() {
        Order mine = new Order("ORD-3", 4L, "Ananya", Channel.TAKEAWAY, null, 100.0,
                OrderStatus.PENDING, LocalDateTime.now());
        when(orderRepository.findById("ORD-3")).thenReturn(Optional.of(mine));
        when(orderRepository.save(mine)).thenReturn(mine);

        assertThat(orderService.cancelOrder("ORD-3", CUSTOMER).getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }
}
