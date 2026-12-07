package org.mifos.processor.bulk.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** {@code camel.*}: the Camel REST server (PHEE-547: these were {@code @Value} injections). */
@Validated
@ConfigurationProperties(prefix = "camel")
public record CamelServerProperties(@DefaultValue("0") int serverPort, @DefaultValue("false") boolean disableSsl) {
}
