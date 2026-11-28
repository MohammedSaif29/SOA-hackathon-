package com.bistrobyte.menu.dto;

import com.bistrobyte.menu.entity.Category;

public class MenuItemResponse {

    private Long itemId;
    private String itemCode;
    private String name;
    private String description;
    private Double price;
    private Category category;
    private Integer prepTime;
    private Boolean availabilityStatus;

    public MenuItemResponse() {
    }

    public MenuItemResponse(Long itemId, String itemCode, String name, String description, Double price, Category category, Integer prepTime, Boolean availabilityStatus) {
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.name = name;
        this.description = description;
        this.price = price;
        this.category = category;
        this.prepTime = prepTime;
        this.availabilityStatus = availabilityStatus;
    }

    public Long getItemId() {
        return itemId;
    }

    public void setItemId(Long itemId) {
        this.itemId = itemId;
    }

    public String getItemCode() {
        return itemCode;
    }

    public void setItemCode(String itemCode) {
        this.itemCode = itemCode;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Double getPrice() {
        return price;
    }

    public void setPrice(Double price) {
        this.price = price;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public Integer getPrepTime() {
        return prepTime;
    }

    public void setPrepTime(Integer prepTime) {
        this.prepTime = prepTime;
    }

    public Boolean getAvailabilityStatus() {
        return availabilityStatus;
    }

    public void setAvailabilityStatus(Boolean availabilityStatus) {
        this.availabilityStatus = availabilityStatus;
    }
}
