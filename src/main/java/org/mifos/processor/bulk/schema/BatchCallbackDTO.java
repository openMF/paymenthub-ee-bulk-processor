package org.mifos.processor.bulk.schema;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class BatchCallbackDTO {

    String clientCorrelationId;
    String batchId;
    String message;
    /**
     * Payees left out of the payment, as the GovStack spec's numberOfFailedCases; absent when none (PHEE-542).
     */
    Integer numberFailedCases;
    /** Each payee left out, as the GovStack spec's failedAccountLookups; absent when none. */
    List<RejectedPayee> failedAccountLookups;

    public BatchCallbackDTO(String clientCorrelationId, String batchId, String message) {
        this(clientCorrelationId, batchId, message, null, null);
    }
}
