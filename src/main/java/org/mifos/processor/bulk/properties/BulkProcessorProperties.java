package org.mifos.processor.bulk.properties;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * {@code bulk-processor.*}: this service as other services reach it (batch account lookup callbacks); no default, set
 * by the deployment (PHEE-547: these were {@code @Value} injections).
 */
@Validated
@ConfigurationProperties(prefix = "bulk-processor")
public record BulkProcessorProperties(@NotBlank String hostname) {
}
