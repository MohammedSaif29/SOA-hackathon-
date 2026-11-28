package com.bistrobyte.order.exception;

import java.util.List;

public class SoldOutItemException extends RuntimeException {

    private final List<String> soldOutItems;

    public SoldOutItemException(String message, List<String> soldOutItems) {
        super(message);
        this.soldOutItems = soldOutItems;
    }

    public List<String> getSoldOutItems() {
        return soldOutItems;
    }
}
