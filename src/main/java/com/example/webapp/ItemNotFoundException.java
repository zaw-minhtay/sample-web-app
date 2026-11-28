package com.example.webapp;

/** No item with the requested id (HTTP 404). */
class ItemNotFoundException extends RuntimeException {

    ItemNotFoundException() {
        super("item not found");
    }
}
