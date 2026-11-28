package com.bistrobyte.order.exception;

/**
 * menu-service could not be reached to confirm availability and prices. The order is refused (HTTP 503)
 * instead of trusting prices sent by the browser, which a user could change.
 */
public class MenuServiceUnavailableException extends RuntimeException {
    public MenuServiceUnavailableException(String message) {
        super(message);
    }
}
