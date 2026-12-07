package org.mifos.processor.bulk.zeebe.worker;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** PHEE-512: what a client is told when its batch failed. */
class SendFailureCallbackWorkerTest {

    @Test
    void aKnownFailureCodeIsGivenWithFixedText() {
        assertThat(SendFailureCallbackWorker.failureMessage("BATCH_ACCOUNT_LOOKUP_FAILED"))
                .isEqualTo("The batch failed: BATCH_ACCOUNT_LOOKUP_FAILED (the payees' accounts could not be looked up)");
    }

    @Test
    void anyOtherCodeIsNotAReasonForThisFailure() {
        // errorCode is also written by other steps, e.g. a progress callback's HTTP status
        assertThat(SendFailureCallbackWorker.failureMessage("500")).isEqualTo("The batch failed");
        assertThat(SendFailureCallbackWorker.failureMessage(null)).isEqualTo("The batch failed");
    }
}
