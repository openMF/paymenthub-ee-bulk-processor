package org.mifos.processor.bulk.properties;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * {@code batch-authorization.*}: where the batch authorizer calls back (PHEE-547: these were {@code @Value}
 * injections).
 */
@Validated
@ConfigurationProperties(prefix = "batch-authorization")
public record BatchAuthorizationProperties(@NotBlank String callbackUrl) {
}
