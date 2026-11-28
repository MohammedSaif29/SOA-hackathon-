package com.bistrobyte.order.client;

import java.util.List;
import java.util.Map;

public class ItemValidationResponseDto {

    private boolean allAvailable;
    private List<String> soldOutItems;
    private List<String> notFoundItems;
    private Map<String, MenuItemDto> validatedItems;

    public ItemValidationResponseDto() {
    }

    public ItemValidationResponseDto(boolean allAvailable, List<String> soldOutItems, List<String> notFoundItems, Map<String, MenuItemDto> validatedItems) {
        this.allAvailable = allAvailable;
        this.soldOutItems = soldOutItems;
        this.notFoundItems = notFoundItems;
        this.validatedItems = validatedItems;
    }

    public boolean isAllAvailable() {
        return allAvailable;
    }

    public void setAllAvailable(boolean allAvailable) {
        this.allAvailable = allAvailable;
    }

    public List<String> getSoldOutItems() {
        return soldOutItems;
    }

    public void setSoldOutItems(List<String> soldOutItems) {
        this.soldOutItems = soldOutItems;
    }

    public List<String> getNotFoundItems() {
        return notFoundItems;
    }

    public void setNotFoundItems(List<String> notFoundItems) {
        this.notFoundItems = notFoundItems;
    }

    public Map<String, MenuItemDto> getValidatedItems() {
        return validatedItems;
    }

    public void setValidatedItems(Map<String, MenuItemDto> validatedItems) {
        this.validatedItems = validatedItems;
    }
}
