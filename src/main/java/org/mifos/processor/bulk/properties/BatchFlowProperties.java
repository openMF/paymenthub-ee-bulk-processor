package org.mifos.processor.bulk.properties;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Everything under {@code config}: which batch steps run, and their settings (PHEE-547, PHEE-417). It replaces 19
 * {@code @Value} injections.
 *
 * <p>
 * Environment variables bind in Spring's canonical form ({@code CONFIG_SPLITTING_SUBBATCHSIZE}) and with the dashes
 * written as underscores, as Gazelle's CR does ({@code CONFIG_SPLITTING_SUB_BATCH_SIZE}): see
 * {@code BatchFlowPropertiesBindingTest}.
 */
@Validated
@ConfigurationProperties(prefix = "config")
public record BatchFlowProperties(@DefaultValue("0.90") double minimumSuccessfulTxRatio, @NotNull @Valid Toggle batchAggregate,
        @NotNull @Valid Toggle partylookup, @NotNull @Valid Enabled authorization, @NotNull @Valid Toggle approval,
        @NotNull @Valid Ordering ordering, @NotNull @Valid Splitting splitting, @NotNull @Valid Formatting formatting,
        @NotNull @Valid Toggle mergeback, @DefaultValue Toggle backpressure,
        @NotNull @Valid CompletionThresholdCheck completionThresholdCheck, @NotNull @Valid Enabled deduplication) {

    /** A step switched with {@code enable}. */
    public record Toggle(@DefaultValue("false") boolean enable) {
    }

    /** A step switched with {@code enabled} (the shipped name for authorization and deduplication). */
    public record Enabled(@DefaultValue("false") boolean enabled) {
    }

    public record Ordering(@DefaultValue("false") boolean enable, @DefaultValue("") String field) {
    }

    public record Splitting(@DefaultValue("false") boolean enable, @DefaultValue("5") int subBatchSize) {
    }

    public record Formatting(@DefaultValue("false") boolean enable, @DefaultValue("DEFAULT") String standard) {
    }

    public record CompletionThresholdCheck(@DefaultValue("false") boolean enable, @DefaultValue("95") int completionThreshold,
            @DefaultValue("10") int maxRetry, @DefaultValue("30") int delay) {
    }
}
