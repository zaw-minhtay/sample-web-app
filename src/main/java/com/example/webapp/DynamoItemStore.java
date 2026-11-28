package com.example.webapp;

import static com.example.webapp.ItemMapping.DESCRIPTION;
import static com.example.webapp.ItemMapping.ID;
import static com.example.webapp.ItemMapping.NAME;
import static com.example.webapp.ItemMapping.UPDATED_AT;
import static com.example.webapp.ItemMapping.s;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.ReturnValue;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemResponse;

/** Keeps items in one DynamoDB table (partition key: id). Terraform creates the table, not the app. */
@Component
class DynamoItemStore implements ItemStore {

    private final DynamoDbClient dynamo;
    private final String table;
    private final Clock clock;

    DynamoItemStore(DynamoDbClient dynamo, @Value("${app.table-name}") String table, Clock clock) {
        this.dynamo = dynamo;
        this.table = table;
        this.clock = clock;
    }

    @Override
    public List<Item> findAll() {
        // A Scan reads the whole table: fine for a small sample. A real app would query by key.
        return dynamo.scanPaginator(request -> request.tableName(table)).items().stream()
                .map(ItemMapping::toItem)
                .sorted(Comparator.comparing(Item::createdAt))
                .toList();
    }

    @Override
    public Optional<Item> findById(String id) {
        GetItemResponse response = dynamo.getItem(request -> request.tableName(table).key(Map.of(ID, s(id))));
        return response.hasItem() ? Optional.of(ItemMapping.toItem(response.item())) : Optional.empty();
    }

    @Override
    public Item create(String name, String description) {
        String now = ItemMapping.timestamp(clock.instant());
        Item item = new Item(UUID.randomUUID().toString(), name, description, now, now);
        dynamo.putItem(request -> request.tableName(table)
                .item(ItemMapping.toAttributes(item))
                .conditionExpression("attribute_not_exists(id)")); // never overwrite an existing item
        return item;
    }

    @Override
    public Optional<Item> update(String id, String name, String description) {
        try {
            UpdateItemResponse response = dynamo.updateItem(request -> request.tableName(table)
                    .key(Map.of(ID, s(id)))
                    .updateExpression("SET #name = :name, #description = :description, #updatedAt = :updatedAt")
                    .conditionExpression("attribute_exists(id)") // update only: never create an item here
                    .expressionAttributeNames(Map.of(
                            "#name", NAME,
                            "#description", DESCRIPTION,
                            "#updatedAt", UPDATED_AT))
                    .expressionAttributeValues(Map.of(
                            ":name", s(name),
                            ":description", s(description),
                            ":updatedAt", s(ItemMapping.timestamp(clock.instant()))))
                    .returnValues(ReturnValue.ALL_NEW));
            return Optional.of(ItemMapping.toItem(response.attributes()));
        } catch (ConditionalCheckFailedException e) {
            return Optional.empty();
        }
    }
}
