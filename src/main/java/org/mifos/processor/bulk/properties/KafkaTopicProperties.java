package org.mifos.processor.bulk.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * {@code kafka.topic.gsma.*}: the GSMA tenants the Kafka consumers use (PHEE-547: these were {@code @Value}
 * injections).
 */
@Validated
@ConfigurationProperties(prefix = "kafka.topic.gsma")
public record KafkaTopicProperties(@DefaultValue("") String payerTenant, @DefaultValue("") String payeeFsp) {
}
