package org.mifos.processor.bulk.schema;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class BatchCallbackDTO {

    String clientCorrelationId;
    String batchId;
    String message;
    /** Payees left out of the payment: the GovStack spec's numberOfFailedCases; absent when none (PHEE-542). */
    @JsonProperty("numberOfFailedCases")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    Integer numberOfFailedCases;
    /** Each payee left out: the GovStack spec's failedAccountLookups; absent when none. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    List<RejectedPayee> failedAccountLookups;

    public BatchCallbackDTO(String clientCorrelationId, String batchId, String message) {
        this(clientCorrelationId, batchId, message, null, null);
    }
}
