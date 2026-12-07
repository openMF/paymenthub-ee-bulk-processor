package org.mifos.processor.bulk;

import jakarta.annotation.PostConstruct;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import org.mifos.processor.bulk.format.Standard;
import org.mifos.processor.bulk.properties.BatchFlowProperties;
import org.mifos.processor.bulk.schema.Transaction;
import org.mifos.processor.bulk.zeebe.worker.WorkerConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class ConfigurationValidator {

    public Logger logger = LoggerFactory.getLogger(this.getClass());

    private String orderingField;

    private int completionRate;

    private int maxThresholdCheckRetry;

    private String standard;

    private int subBatchSize;

    @Autowired
    private WorkerConfig workerConfig;

    @PostConstruct
    private void validate() {
        if (workerConfig.isOrderingWorkerEnabled) {
            validateOrderingConfig();
        }
        if (workerConfig.isCompletionThresholdCheckEnabled) {
            validateCompletionThresholdConfig();
            validateMaxRetryFromThresholdCheck();
        }
        if (workerConfig.isFormattingWorkerEnabled) {
            validateFormattingStandard();
        }
        if (workerConfig.isSplittingWorkerEnabled && subBatchSize < 1) {
            // 0 made splitting loop until the heap ran out on the first batch (PHEE-507 review)
            throw new ConfigurationValidationException("config.splitting.sub-batch-size must be 1 or more, not " + subBatchSize);
        }
    }

    private void validateMaxRetryFromThresholdCheck() {
        if (maxThresholdCheckRetry <= 0) {
            logger.error("Invalid maxThresholdCheckRetry count set. Needs to be +ve integer");
            throw new ConfigurationValidationException("Invalid maxThresholdCheckRetry count set. Needs to be +ve integer");
        }
    }

    // validates the standard to be used for formatting
    private void validateFormattingStandard() {
        String std = this.standard.toUpperCase();
        try {
            Standard standardEnum = Standard.valueOf(std);
            logger.info("Configured formatting standard as >> {}", standardEnum.name());
            return;
        } catch (Exception e) {
            logger.debug(e.getMessage());
        }
        List<String> possibleStandards = new ArrayList<>();
        for (Field f : Standard.class.getFields()) {
            possibleStandards.add(f.getName());
        }
        throw new ConfigurationValidationException(
                "Invalid standard configured for formatting data. Possible values are [" + String.join(",", possibleStandards) + "]");
    }

    // validates the ordering configuration
    private void validateOrderingConfig() {
        List<String> possibleOrderingFields = new ArrayList<>();

        for (Field field : Transaction.class.getDeclaredFields()) {
            possibleOrderingFields.add(field.getName());
        }

        if (!possibleOrderingFields.contains(orderingField)) {
            throw new ConfigurationValidationException(
                    "Invalid ordering field, possible values are [" + String.join(",", possibleOrderingFields) + "]");
        }
    }

    // validates the success threshold related configuration
    private void validateCompletionThresholdConfig() {
        if (completionRate <= 0 || completionRate > 100) {
            throw new ConfigurationValidationException("Invalid completion threshold value configured (value=" + completionRate + ").");
        }

        if (completionRate < 50) {
            logger.warn("It is advised to set the completion threshold greater than 50. Currently configured as {}", completionRate);
        }
    }

    // this exception is thrown when unexpected application config is set, and can't pass the ConfigurationValidator
    public static class ConfigurationValidationException extends RuntimeException {

        ConfigurationValidationException(String message) {
            super(message);
        }
    }

    /** Settings from {@link BatchFlowProperties} (PHEE-547: these were {@code @Value} fields). */
    @Autowired
    void useBatchFlowProperties(BatchFlowProperties config) {
        this.orderingField = config.ordering().field();
        this.completionRate = config.completionThresholdCheck().completionThreshold();
        this.maxThresholdCheckRetry = config.completionThresholdCheck().maxRetry();
        this.standard = config.formatting().standard();
        this.subBatchSize = config.splitting().subBatchSize();
    }
}
