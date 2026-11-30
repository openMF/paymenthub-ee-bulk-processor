package org.mifos.processor.bulk.zeebe.worker;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** PHEE-512: what a client is told when its batch failed. */
class SendFailureCallbackWorkerTest {

    @Test
    void theMessageSaysWhyWhenTheFlowDoes() {
        assertThat(SendFailureCallbackWorker.failureMessage("BATCH_ACCOUNT_LOOKUP_FAILED", "account-mapper down"))
                .isEqualTo("The batch failed: BATCH_ACCOUNT_LOOKUP_FAILED - account-mapper down");
        assertThat(SendFailureCallbackWorker.failureMessage("ORDERING_FAILED", null)).isEqualTo("The batch failed: ORDERING_FAILED");
        assertThat(SendFailureCallbackWorker.failureMessage(null, "ignored without a code")).isEqualTo("The batch failed");
    }
}
