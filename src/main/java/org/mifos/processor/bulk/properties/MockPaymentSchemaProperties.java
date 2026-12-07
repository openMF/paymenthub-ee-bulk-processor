package org.mifos.processor.bulk.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * {@code mock-payment-schema.*}: the batch authorizer (mock payment schema) (PHEE-547: these were {@code @Value}
 * injections).
 */
@Validated
@ConfigurationProperties(prefix = "mock-payment-schema")
public record MockPaymentSchemaProperties(@DefaultValue("") String contactpoint, @DefaultValue Endpoints endpoints) {

    public record Endpoints(@DefaultValue("/batches/") String authorization) {
    }
}
