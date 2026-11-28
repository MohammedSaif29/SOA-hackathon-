package com.bistrobyte.order.dto;

import com.bistrobyte.order.entity.Channel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public class CreateOrderRequest {

    /** Ignored: the order is always linked to the user in the JWT (kept so older clients still work). */
    private Long userId;

    @NotBlank(message = "Customer name is required")
    private String customerName;

    @NotNull(message = "Channel is required (DINE_IN, TAKEAWAY, DELIVERY)")
    private Channel channel;

    private String tableNumber; // Required for DINE_IN

    @NotEmpty(message = "Order must contain at least one item")
    @Valid
    private List<OrderItemRequest> items;

    public CreateOrderRequest() {
    }

    public CreateOrderRequest(Long userId, String customerName, Channel channel, String tableNumber, List<OrderItemRequest> items) {
        this.userId = userId;
        this.customerName = customerName;
        this.channel = channel;
        this.tableNumber = tableNumber;
        this.items = items;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public Channel getChannel() {
        return channel;
    }

    public void setChannel(Channel channel) {
        this.channel = channel;
    }

    public String getTableNumber() {
        return tableNumber;
    }

    public void setTableNumber(String tableNumber) {
        this.tableNumber = tableNumber;
    }

    public List<OrderItemRequest> getItems() {
        return items;
    }

    public void setItems(List<OrderItemRequest> items) {
        this.items = items;
    }
}
