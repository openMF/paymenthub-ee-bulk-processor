package org.mifos.processor.bulk.properties;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * {@code csv.*}: the batch CSV's expected columns, and its largest accepted size in bytes (PHEE-547: these were
 * {@code @Value} injections). A blank column name (a trailing comma in {@code csv.columnNames}) stops startup: rows
 * would otherwise never match the column count.
 */
@Validated
@ConfigurationProperties(prefix = "csv")
public record CsvProperties(@NotEmpty List<@NotBlank String> columnNames, @DefaultValue("100000") int size) {
}
