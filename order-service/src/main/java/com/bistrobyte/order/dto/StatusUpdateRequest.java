package com.bistrobyte.order.dto;

import com.bistrobyte.order.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;

public class StatusUpdateRequest {

    @NotNull(message = "Order status is required")
    private OrderStatus status;

    public StatusUpdateRequest() {
    }

    public StatusUpdateRequest(OrderStatus status) {
        this.status = status;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }
}
