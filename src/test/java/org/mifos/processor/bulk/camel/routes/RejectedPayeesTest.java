package org.mifos.processor.bulk.camel.routes;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mifos.processor.bulk.schema.BatchCallbackDTO;
import org.mifos.processor.bulk.schema.BeneficiaryDTO;
import org.mifos.processor.bulk.schema.RejectedPayee;
import org.mifos.processor.bulk.schema.Transaction;
import org.mifos.processor.bulk.schema.TransactionResult;

/**
 * A payee the batch account lookup can't resolve is left out and the rest are paid (as before); the source is now told
 * which, with a reason (PHEE-542).
 */
class RejectedPayeesTest {

    private static Transaction row(String requestId, String payee) {
        Transaction t = new Transaction();
        t.setRequestId(requestId);
        t.setPayeeIdentifier(payee);
        t.setAmount("10");
        return t;
    }

    private static BeneficiaryDTO registered(String payee) {
        BeneficiaryDTO b = new BeneficiaryDTO();
        b.setPayeeIdentity(payee);
        b.setFinancialAddress("000000003");
        b.setBankingInstitutionCode("redbank");
        return b;
    }

    @Test
    void anUnregisteredPayeeIsLeftOutAndRecorded_theOthersGoOn() {
        List<TransactionResult> results = new ArrayList<>();
        List<Transaction> kept = new ArrayList<>();
        List<RejectedPayee> rejected = new ArrayList<>();

        new AccountLookupCallbackRoute().updateTransactionStatus(List.of(row("r1", "0423810478"), row("r2", "0423999999")),
                List.of(registered("0423810478")), results, kept, rejected);

        assertThat(kept).extracting(Transaction::getRequestId).containsExactly("r1");
        assertThat(rejected).containsExactly(new RejectedPayee("r2", "0423999999", "RJCT", "AC03", RejectedPayee.NOT_REGISTERED));
    }

    @Test
    void zeebesListOfMapsBecomesRejectedPayees() {
        ObjectMapper objectMapper = new ObjectMapper();
        Object fromZeebe = List.of(Map.of("instructionID", "r2", "payeeFunctionalID", "0423999999", "status", "RJCT", "reasonCode", "AC03",
                "failureReason", RejectedPayee.NOT_REGISTERED));

        assertThat(SendCallbackRoute.rejectedPayees(fromZeebe, objectMapper))
                .containsExactly(new RejectedPayee("r2", "0423999999", "RJCT", "AC03", RejectedPayee.NOT_REGISTERED));
        assertThat(SendCallbackRoute.rejectedPayees(null, objectMapper)).isEmpty();
        assertThat(SendCallbackRoute.rejectedPayees(List.of(), objectMapper)).isEmpty();
    }

    @Test
    void theCallbackListsThemOnlyWhenThereAreAny() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        JsonNode plain = objectMapper.readTree(objectMapper.writeValueAsString(new BatchCallbackDTO("c1", "b1", "done")));
        assertThat(plain.has("numberFailedCases")).isFalse();
        assertThat(plain.has("failedAccountLookups")).isFalse();

        RejectedPayee one = new RejectedPayee("r2", "0423999999", "RJCT", "AC03", RejectedPayee.NOT_REGISTERED);
        JsonNode withRejections = objectMapper
                .readTree(objectMapper.writeValueAsString(new BatchCallbackDTO("c1", "b1", "done", 1, List.of(one))));
        assertThat(withRejections.get("numberFailedCases").asInt()).isEqualTo(1);
        assertThat(withRejections.get("failedAccountLookups").get(0).get("instructionID").asText()).isEqualTo("r2");
        assertThat(withRejections.get("failedAccountLookups").get(0).get("reasonCode").asText()).isEqualTo("AC03");
    }
}
