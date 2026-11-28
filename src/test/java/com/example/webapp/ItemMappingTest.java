package com.example.webapp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

/** Checks the conversion between Item and a DynamoDB item, without DynamoDB. */
class ItemMappingTest {

    private static final Item BOOK = new Item("1f0e4c2a-0000-4000-8000-000000000001", "Book", "Read later",
            "2026-01-01T00:00:00.000Z", "2026-01-02T00:00:00.000Z");

    @Test
    void roundTripKeepsEveryField() {
        assertEquals(BOOK, ItemMapping.toItem(ItemMapping.toAttributes(BOOK)));
    }

    @Test
    void missingDescriptionBecomesEmpty() {
        Map<String, AttributeValue> attributes = new HashMap<>(ItemMapping.toAttributes(BOOK));
        attributes.remove(ItemMapping.DESCRIPTION);

        assertEquals("", ItemMapping.toItem(attributes).description());
    }

    @Test
    void timestampsAreFixedWidthSoTheySortInTimeOrder() {
        String whole = ItemMapping.timestamp(Instant.parse("2026-01-01T00:00:00Z"));
        String later = ItemMapping.timestamp(Instant.parse("2026-01-01T00:00:00.100Z"));

        assertEquals("2026-01-01T00:00:00.000Z", whole);
        assertTrue(whole.compareTo(later) < 0, "the earlier time must sort first");
    }
}
