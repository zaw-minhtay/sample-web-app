package com.example.webapp;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** An {@link ItemStore} in memory, for the tests: no DynamoDB needed. */
class InMemoryItemStore implements ItemStore {

    private static final String TIME = "2026-01-01T00:00:00.000Z";

    private final Map<String, Item> items = new LinkedHashMap<>(); // keeps creation order
    private int next;
    private RuntimeException failure;

    /** From now on, every call throws this, as if DynamoDB were unreachable. */
    void failWith(RuntimeException failure) {
        this.failure = failure;
    }

    @Override
    public List<Item> findAll() {
        check();
        return List.copyOf(items.values());
    }

    @Override
    public Optional<Item> findById(String id) {
        check();
        return Optional.ofNullable(items.get(id));
    }

    @Override
    public Item create(String name, String description) {
        check();
        Item item = new Item("item-" + ++next, name, description, TIME, TIME);
        items.put(item.id(), item);
        return item;
    }

    @Override
    public Optional<Item> update(String id, String name, String description) {
        check();
        Item old = items.get(id);
        if (old == null) {
            return Optional.empty();
        }
        Item updated = new Item(id, name, description, old.createdAt(), TIME);
        items.put(id, updated);
        return Optional.of(updated);
    }

    private void check() {
        if (failure != null) {
            throw failure;
        }
    }
}
