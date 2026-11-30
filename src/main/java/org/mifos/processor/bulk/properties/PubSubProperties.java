package org.mifos.processor.bulk.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.boot.context.properties.bind.Name;
import org.springframework.validation.annotation.Validated;

/** {@code pubsub.*}: the GovStack pub-sub room and event (PHEE-547: these were {@code @Value} injections). */
@Validated
@ConfigurationProperties(prefix = "pubsub")
public record PubSubProperties(@DefaultValue Room room, @DefaultValue Event event) {

    /** {@code class} is a Java keyword, so the component has another name. */
    public record Room(@DefaultValue("") String code, @Name("class") @DefaultValue("") String roomClass) {
    }

    public record Event(@DefaultValue("") String type) {
    }
}
