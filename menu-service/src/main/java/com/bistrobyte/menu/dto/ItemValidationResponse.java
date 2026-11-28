package com.bistrobyte.menu.dto;

import java.util.List;
import java.util.Map;

public class ItemValidationResponse {

    private boolean allAvailable;
    private List<String> soldOutItems;
    private List<String> notFoundItems;
    private Map<String, MenuItemResponse> validatedItems;

    public ItemValidationResponse() {
    }

    public ItemValidationResponse(boolean allAvailable, List<String> soldOutItems, List<String> notFoundItems, Map<String, MenuItemResponse> validatedItems) {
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

    public Map<String, MenuItemResponse> getValidatedItems() {
        return validatedItems;
    }

    public void setValidatedItems(Map<String, MenuItemResponse> validatedItems) {
        this.validatedItems = validatedItems;
    }
}
