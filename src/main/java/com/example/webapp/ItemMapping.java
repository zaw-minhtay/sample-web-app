package com.example.webapp;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Map;

import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

/** Converts between an {@link Item} and a DynamoDB item (a map of attribute values). */
final class ItemMapping {

    static final String ID = "id";
    static final String NAME = "name";
    static final String DESCRIPTION = "description";
    static final String CREATED_AT = "createdAt";
    static final String UPDATED_AT = "updatedAt";

    // Fixed width (always milliseconds), so the strings sort in time order.
    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    private ItemMapping() {
    }

    static String timestamp(Instant instant) {
        return TIMESTAMP.format(instant);
    }

    static Map<String, AttributeValue> toAttributes(Item item) {
        return Map.of(
                ID, s(item.id()),
                NAME, s(item.name()),
                DESCRIPTION, s(item.description()),
                CREATED_AT, s(item.createdAt()),
                UPDATED_AT, s(item.updatedAt()));
    }

    static Item toItem(Map<String, AttributeValue> attributes) {
        return new Item(
                attributes.get(ID).s(),
                attributes.get(NAME).s(),
                attributes.containsKey(DESCRIPTION) ? attributes.get(DESCRIPTION).s() : "",
                attributes.get(CREATED_AT).s(),
                attributes.get(UPDATED_AT).s());
    }

    static AttributeValue s(String value) {
        return AttributeValue.fromS(value);
    }
}
