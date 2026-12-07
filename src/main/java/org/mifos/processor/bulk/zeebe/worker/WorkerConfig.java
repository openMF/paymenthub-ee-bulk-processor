package org.mifos.processor.bulk.zeebe.worker;

import org.mifos.processor.bulk.properties.BatchFlowProperties;
import org.springframework.stereotype.Component;

/** Which batch steps run, from {@link BatchFlowProperties} (PHEE-547: these were ten {@code @Value} fields). */
@Component
public class WorkerConfig {

    public final boolean isBatchAggregateEnabled;
    public final boolean isPartyLookUpWorkerEnabled;
    public final boolean isApprovalWorkerEnabled;
    public final boolean isOrderingWorkerEnabled;
    public final boolean isSplittingWorkerEnabled;
    public final boolean isFormattingWorkerEnabled;
    public final boolean isMergeBackWorkerEnabled;
    public final boolean isCompletionThresholdCheckEnabled;
    public final boolean isTransactionDeduplicationEnabled;
    public final boolean isAuthorizationWorkerEnabled;

    public WorkerConfig(BatchFlowProperties config) {
        this.isBatchAggregateEnabled = config.batchAggregate().enable();
        this.isPartyLookUpWorkerEnabled = config.partylookup().enable();
        this.isApprovalWorkerEnabled = config.approval().enable();
        this.isOrderingWorkerEnabled = config.ordering().enable();
        this.isSplittingWorkerEnabled = config.splitting().enable();
        this.isFormattingWorkerEnabled = config.formatting().enable();
        this.isMergeBackWorkerEnabled = config.mergeback().enable();
        this.isCompletionThresholdCheckEnabled = config.completionThresholdCheck().enable();
        this.isTransactionDeduplicationEnabled = config.deduplication().enabled();
        this.isAuthorizationWorkerEnabled = config.authorization().enabled();
    }
}
