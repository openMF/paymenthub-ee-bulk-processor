package org.mifos.processor.bulk.camel.routes;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.camunda.zeebe.client.impl.ZeebeObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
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
        t.setCurrency("USD");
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
        assertThat(rejected)
                .containsExactly(new RejectedPayee("r2", "0423999999", "RJCT", "AC03", RejectedPayee.NOT_REGISTERED, "10", "USD"));
    }

    private static final RejectedPayee ONE = new RejectedPayee("r2", "0423999999", "RJCT", "AC03", RejectedPayee.NOT_REGISTERED, "10",
            "USD");

    @Test
    void whatZeebesMapperWritesReadsBackAsRejectedPayees() {
        // the route sets the variable through the Zeebe client; the send-callback job gets it back as JSON maps
        ZeebeObjectMapper zeebe = new ZeebeObjectMapper();
        Object fromZeebe = zeebe.fromJsonAsMap(zeebe.toJson(Map.of("rejectedPayees", List.of(ONE)))).get("rejectedPayees");

        assertThat(SendCallbackRoute.rejectedPayees(fromZeebe, new ObjectMapper())).containsExactly(ONE);
        assertThat(SendCallbackRoute.rejectedPayees(null, new ObjectMapper())).isEmpty();
        assertThat(SendCallbackRoute.rejectedPayees(List.of(), new ObjectMapper())).isEmpty();
    }

    @Test
    void anUnreadableValueIsLeftOut_andTheCallbackStillGoes() throws Exception {
        String body = SendCallbackRoute.callbackBody("c1", "b1", "done", List.of("not a payee"), new ObjectMapper());
        assertThat(new ObjectMapper().readTree(body).get("message").asText()).isEqualTo("done");
        // a field added later doesn't break an older reader
        Object withExtra = List.of(Map.of("instructionID", "r2", "payeeFunctionalID", "0423999999", "status", "RJCT", "reasonCode", "AC03",
                "failureReason", RejectedPayee.NOT_REGISTERED, "amount", "10", "currency", "USD", "newField", "x"));
        assertThat(SendCallbackRoute.rejectedPayees(withExtra, new ObjectMapper())).containsExactly(ONE);
    }

    @Test
    void theCallbackBodyUsesTheSpecsNames_onlyWhenThereAreRejections() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        JsonNode plain = objectMapper.readTree(SendCallbackRoute.callbackBody("c1", "b1", "done", null, objectMapper));
        assertThat(plain.has("numberOfFailedCases")).isFalse();
        assertThat(plain.has("failedAccountLookups")).isFalse();
        assertThat(plain.has("clientCorrelationId")).isTrue();

        JsonNode withRejections = objectMapper.readTree(SendCallbackRoute.callbackBody("c1", "b1", "done",
                new ZeebeObjectMapper().fromJsonAsMap(new ZeebeObjectMapper().toJson(Map.of("v", List.of(ONE)))).get("v"), objectMapper));
        assertThat(withRejections.get("numberOfFailedCases").asInt()).isEqualTo(1);
        assertThat(withRejections.get("failedAccountLookups").get(0).get("instructionID").asText()).isEqualTo("r2");
        assertThat(withRejections.get("failedAccountLookups").get(0).get("reasonCode").asText()).isEqualTo("AC03");
    }
}
