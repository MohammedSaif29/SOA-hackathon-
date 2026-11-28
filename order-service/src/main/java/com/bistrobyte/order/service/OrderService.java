package com.bistrobyte.order.service;

import com.bistrobyte.order.client.*;
import com.bistrobyte.order.dto.*;
import com.bistrobyte.order.entity.*;
import com.bistrobyte.order.exception.MenuServiceUnavailableException;
import com.bistrobyte.order.exception.SoldOutItemException;
import com.bistrobyte.order.security.AuthUser;
import com.bistrobyte.order.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private static final Logger logger = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final MenuServiceClient menuServiceClient;

    public OrderService(OrderRepository orderRepository, MenuServiceClient menuServiceClient) {
        this.orderRepository = orderRepository;
        this.menuServiceClient = menuServiceClient;
    }

    /**
     * Places an order for the signed-in user. The user id comes from the verified JWT, never from the request
     * body, so nobody can place (or later read) orders as someone else. Prices always come from menu-service.
     */
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request, AuthUser me) {
        // FIX: tableNumber was documented as required for DINE_IN but never enforced.
        if (request.getChannel() == Channel.DINE_IN
                && (request.getTableNumber() == null || request.getTableNumber().isBlank())) {
            throw new IllegalArgumentException("Table number is required for dine-in orders");
        }

        // 1. Inter-Service Validation: Check availability of all requested items via Menu Service
        List<String> itemIdentifiers = request.getItems().stream()
                .map(OrderItemRequest::getItemId)
                .collect(Collectors.toList());

        Map<String, MenuItemDto> validatedItems = new HashMap<>();

        try {
            ItemValidationResponseDto validation = menuServiceClient.validateItems(
                    new ItemValidationRequestDto(itemIdentifiers));

            if (validation != null) {
                if (!validation.isAllAvailable()) {
                    List<String> soldOut = validation.getSoldOutItems() != null ? validation.getSoldOutItems() : List.of();
                    List<String> notFound = validation.getNotFoundItems() != null ? validation.getNotFoundItems() : List.of();
                    // FIX: previously an unknown item id produced "...sold out: " with an empty list.
                    if (!soldOut.isEmpty()) {
                        logger.warn("Order rejected due to sold-out items: {}", soldOut);
                        throw new SoldOutItemException(
                                "Order rejected: The following menu items are currently sold out: " + String.join(", ", soldOut),
                                soldOut
                        );
                    }
                    if (!notFound.isEmpty()) {
                        logger.warn("Order rejected due to unknown menu items: {}", notFound);
                        throw new IllegalArgumentException(
                                "Order rejected: These menu items do not exist: " + String.join(", ", notFound));
                    }
                }
                if (validation.getValidatedItems() != null) {
                    validatedItems = validation.getValidatedItems();
                }
            }
        } catch (SoldOutItemException | IllegalArgumentException e) {
            throw e; // business rejections must reach the client
        } catch (Exception e) {
            // SECURITY FIX: the old "fallback mode" accepted the prices sent by the browser when menu-service was
            // down, so a user could pay any price they liked. Now the order is refused and can be retried.
            logger.warn("Menu service unavailable, order refused: {}", e.getMessage());
            throw new MenuServiceUnavailableException(
                    "We couldn't confirm prices with the menu service right now. Please try again in a moment.");
        }

        // 2. Generate unique Order ID
        // FIX: the old random "ORD-88xx" generator could collide with an existing order id, and
        // JpaRepository.save() would then silently MERGE over (overwrite) that existing order.
        String orderId = generateUniqueOrderId();

        Order order = new Order(
                orderId,
                me.userId(),
                request.getCustomerName(),
                request.getChannel(),
                request.getTableNumber(),
                0.0,
                OrderStatus.PENDING,
                LocalDateTime.now()
        );

        double calculatedTotal = 0.0;

        // 3. Build Order Items & Compute Subtotals
        for (OrderItemRequest itemReq : request.getItems()) {
            MenuItemDto menuInfo = validatedItems.get(itemReq.getItemId());
            if (menuInfo == null || menuInfo.getPrice() == null) {
                throw new IllegalArgumentException("Order rejected: menu item " + itemReq.getItemId() + " could not be priced");
            }

            // Name and price always come from menu-service; anything the client sent for them is ignored.
            String itemName = menuInfo.getName();
            Double itemPrice = menuInfo.getPrice();

            double subtotal = itemPrice * itemReq.getQuantity();
            calculatedTotal += subtotal;

            OrderItem orderItem = new OrderItem(
                    itemReq.getItemId(),
                    itemName,
                    itemReq.getQuantity(),
                    itemPrice,
                    subtotal
            );

            order.addItem(orderItem);
        }

        order.setTotalAmount(Math.round(calculatedTotal * 100.0) / 100.0);

        Order saved = orderRepository.save(order);
        logger.info("New order placed: ID={}, user={}, channel={}, total=₹{}",
                saved.getOrderId(), me.username(), saved.getChannel(), saved.getTotalAmount());

        return mapToResponse(saved);
    }

    private String generateUniqueOrderId() {
        for (int attempt = 0; attempt < 20; attempt++) {
            String candidate = "ORD-" + (10000 + java.util.concurrent.ThreadLocalRandom.current().nextInt(90000));
            if (!orderRepository.existsById(candidate)) {
                return candidate;
            }
        }
        return "ORD-" + System.currentTimeMillis();
    }

    public OrderResponse getOrderById(String orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NoSuchElementException("Order not found with ID: " + orderId));
        return mapToResponse(order);
    }

    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<OrderResponse> getOrdersByStatus(OrderStatus status) {
        return orderRepository.findByStatus(status).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<OrderResponse> getKitchenOrders() {
        // Kitchen orders: PENDING and PREPARING need active kitchen execution
        return orderRepository.findByStatusIn(List.of(OrderStatus.PENDING, OrderStatus.PREPARING)).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<OrderResponse> getOrdersByUserId(Long userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /** Single order: staff can open any order, customers only their own. */
    public OrderResponse getOrderForUser(String orderId, AuthUser me) {
        Order order = findOrder(orderId);
        checkOwnerOrStaff(order, me);
        return mapToResponse(order);
    }

    /** A user's orders: yourself, or any user if you are staff. */
    public List<OrderResponse> getOrdersByUserIdForUser(Long userId, AuthUser me) {
        if (!me.isStaff() && !userId.equals(me.userId())) {
            throw new AccessDeniedException("You can only view your own orders.");
        }
        return getOrdersByUserId(userId);
    }

    public List<OrderResponse> getMyOrders(AuthUser me) {
        return getOrdersByUserId(me.userId());
    }

    /** Customers can cancel their own order while the kitchen hasn't started it yet. */
    @Transactional
    public OrderResponse cancelOrder(String orderId, AuthUser me) {
        Order order = findOrder(orderId);
        checkOwnerOrStaff(order, me);
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new IllegalStateException("Only orders that are still pending can be cancelled (this one is "
                    + order.getStatus().name().toLowerCase() + ").");
        }
        order.setStatus(OrderStatus.CANCELLED);
        logger.info("Order [{}] cancelled by {}", orderId, me.username());
        return mapToResponse(orderRepository.save(order));
    }

    /** Hard delete (admin only, enforced in SecurityConfig). */
    @Transactional
    public void deleteOrder(String orderId) {
        Order order = findOrder(orderId);
        orderRepository.delete(order);
        logger.info("Order [{}] deleted", orderId);
    }

    /** Aggregates for the public website: no names, users or individual orders. */
    public PublicStatsResponse getPublicStats() {
        long served = 0;
        Map<String, Integer> quantities = new TreeMap<>();
        for (Order o : orderRepository.findAll()) {
            if (o.getStatus() == OrderStatus.CANCELLED) continue;
            served++;
            for (OrderItem item : o.getItems()) {
                quantities.merge(item.getItemId(), item.getQuantity(), Integer::sum);
            }
        }
        return new PublicStatsResponse(served, quantities);
    }

    private Order findOrder(String orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new NoSuchElementException("Order not found with ID: " + orderId));
    }

    private static void checkOwnerOrStaff(Order order, AuthUser me) {
        boolean owner = order.getUserId() != null && order.getUserId().equals(me.userId());
        if (!owner && !me.isStaff()) {
            throw new AccessDeniedException("This order belongs to another account.");
        }
    }

    @Transactional
    public OrderResponse updateOrderStatus(String orderId, OrderStatus newStatus) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NoSuchElementException("Order not found with ID: " + orderId));

        OrderStatus oldStatus = order.getStatus();
        order.setStatus(newStatus);
        Order updated = orderRepository.save(order);

        logger.info("Order [{}] status updated: {} -> {}", orderId, oldStatus, newStatus);
        return mapToResponse(updated);
    }

    private OrderResponse mapToResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(item -> new OrderItemResponse(
                        item.getItemId(),
                        item.getName(),
                        item.getQuantity(),
                        item.getPrice(),
                        item.getSubtotal()
                ))
                .collect(Collectors.toList());

        return new OrderResponse(
                order.getOrderId(),
                order.getUserId(),
                order.getCustomerName(),
                order.getChannel(),
                order.getTableNumber(),
                order.getTotalAmount(),
                order.getStatus(),
                order.getCreatedAt(),
                itemResponses
        );
    }
}
