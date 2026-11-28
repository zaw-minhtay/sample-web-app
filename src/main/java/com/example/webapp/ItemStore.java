package com.example.webapp;

import java.util.List;
import java.util.Optional;

/** Where items are kept: DynamoDB in the app ({@link DynamoItemStore}), a map in the tests. */
interface ItemStore {

    /** All items, oldest first. */
    List<Item> findAll();

    Optional<Item> findById(String id);

    Item create(String name, String description);

    /** The updated item, or empty if there is no item with this id. */
    Optional<Item> update(String id, String name, String description);
}
