package com.bistrobyte.menu.dto;

import jakarta.validation.constraints.NotNull;

public class AvailabilityUpdateRequest {

    @NotNull(message = "Availability status is required")
    private Boolean availabilityStatus;

    public AvailabilityUpdateRequest() {
    }

    public AvailabilityUpdateRequest(Boolean availabilityStatus) {
        this.availabilityStatus = availabilityStatus;
    }

    public Boolean getAvailabilityStatus() {
        return availabilityStatus;
    }

    public void setAvailabilityStatus(Boolean availabilityStatus) {
        this.availabilityStatus = availabilityStatus;
    }
}
