package com.example.webapp;

/**
 * One stored item, as returned by the API. The id is a random UUID chosen when the item is
 * created; the times are UTC, in a fixed-width ISO-8601 format (see {@link ItemMapping}).
 */
public record Item(String id, String name, String description, String createdAt, String updatedAt) {
}
