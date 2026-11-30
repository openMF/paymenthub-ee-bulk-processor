package org.mifos.processor.bulk.properties;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * {@code application.*}: the S3 bucket that holds the batch files (PHEE-547: seven {@code @Value} injections).
 */
@Validated
@ConfigurationProperties(prefix = "application")
public record ApplicationProperties(@NotBlank String bucketName) {
}
