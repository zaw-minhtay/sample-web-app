package com.example.webapp;

import java.net.URI;
import java.time.Clock;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClientBuilder;

/**
 * The DynamoDB client. Region and credentials come from the environment: in the cluster, the
 * Deployment sets AWS_REGION, and EKS Pod Identity gives the pod short-lived credentials.
 */
@Configuration
class DynamoConfig {

    @Bean
    DynamoDbClient dynamoDbClient(@Value("${app.dynamodb-endpoint}") String endpoint) {
        DynamoDbClientBuilder builder = DynamoDbClient.builder();
        if (!endpoint.isBlank()) {
            builder.endpointOverride(URI.create(endpoint)); // DynamoDB Local, on your machine only
        }
        return builder.build();
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
