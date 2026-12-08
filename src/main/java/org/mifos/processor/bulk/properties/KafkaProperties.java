package org.mifos.processor.bulk.properties;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * {@code kafka.*}: the broker, the topics bulk-processor creates, and the GSMA tenants its consumers use (PHEE-547:
 * these were {@code @Value} injections).
 */
@Validated
@ConfigurationProperties(prefix = "kafka")
public record KafkaProperties(@NotBlank String bootstrapAddress, @NotNull @Valid Topic topic) {

    public record Topic(@NotNull @Valid Gsma gsma, @NotNull @Valid Slcb slcb) {
    }

    /**
     * The GSMA topic, the tenant that starts the international remittance flow for its messages, and the FSP it pays.
     */
    public record Gsma(@NotBlank String name, @DefaultValue("") String payerTenant, @DefaultValue("") String payeeFsp) {
    }

    public record Slcb(@NotBlank String name) {
    }
}
