package com.bistrobyte.order.client;

import java.util.List;

public class ItemValidationRequestDto {

    private List<String> itemIdentifiers;

    public ItemValidationRequestDto() {
    }

    public ItemValidationRequestDto(List<String> itemIdentifiers) {
        this.itemIdentifiers = itemIdentifiers;
    }

    public List<String> getItemIdentifiers() {
        return itemIdentifiers;
    }

    public void setItemIdentifiers(List<String> itemIdentifiers) {
        this.itemIdentifiers = itemIdentifiers;
    }
}
