package com.bistrobyte.menu.dto;

import java.util.List;

public class ItemValidationRequest {

    private List<String> itemIdentifiers; // Can be itemCode (e.g. "m1") or itemId string (e.g. "1")

    public ItemValidationRequest() {
    }

    public ItemValidationRequest(List<String> itemIdentifiers) {
        this.itemIdentifiers = itemIdentifiers;
    }

    public List<String> getItemIdentifiers() {
        return itemIdentifiers;
    }

    public void setItemIdentifiers(List<String> itemIdentifiers) {
        this.itemIdentifiers = itemIdentifiers;
    }
}
