package org.mifos.processor.bulk.zeebe.worker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mifos.processor.bulk.schema.BatchDTO;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

/** PHEE-507: the batchStatus worker was never created, and called the bff without a token. */
class BatchStatusWorkerTest {

    @Test
    void theWorkerIsAComponentSoTheBatchStatusTaskIsServed() {
        assertThat(BatchStatusWorker.class.getAnnotation(Component.class)).isNotNull();
    }

    @Test
    void theSummaryIsAskedForWithTheTenantAndABearerToken() throws Exception {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer bff = MockRestServiceServer.bindTo(restTemplate).build();
        bff.expect(requestTo("http://bff/api/v1/batch?batchId=b-1")).andExpect(header("Platform-TenantId", "greenbank"))
                .andExpect(header("Authorization", "Bearer token-1")).andExpect(header("Accept", "application/json"))
                .andRespond(withSuccess("{\"total\":4,\"successful\":3}", MediaType.APPLICATION_JSON));
        BatchStatusWorker worker = new BatchStatusWorker();
        worker.objectMapper = new ObjectMapper();

        BatchDTO summary = worker.batchSummary(restTemplate, "http://bff/api/v1/batch", "b-1", "greenbank", "token-1");

        bff.verify();
        assertThat(BatchStatusWorker.successPercentage(summary)).isEqualTo(75f);
    }

    @Test
    void aSummaryWithoutCountsIsZeroNotAnException() {
        assertThat(BatchStatusWorker.successPercentage(null)).isZero();
        assertThat(BatchStatusWorker.successPercentage(new BatchDTO())).isZero();
    }

    @Test
    void aSummaryThatIsNotJsonFailsWithTheUrlAndContentType() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer bff = MockRestServiceServer.bindTo(restTemplate).build();
        bff.expect(requestTo("http://bff/api/v1/batch?batchId=b-1")).andRespond(withSuccess("<BatchDTO/>", MediaType.APPLICATION_XML));
        BatchStatusWorker worker = new BatchStatusWorker();
        worker.objectMapper = new ObjectMapper();

        org.assertj.core.api.Assertions
                .assertThatThrownBy(() -> worker.batchSummary(restTemplate, "http://bff/api/v1/batch", "b-1", "greenbank", "token-1"))
                .hasMessageContaining("application/xml").hasMessageContaining("batchId=b-1");
    }

    @Test
    void aBatchTheBffDoesNotHaveYetIsNullNotAFailure() throws Exception {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer bff = MockRestServiceServer.bindTo(restTemplate).build();
        bff.expect(requestTo("http://bff/api/v1/batch?batchId=b-1"))
                .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators
                        .withStatus(org.springframework.http.HttpStatus.NOT_FOUND));
        BatchStatusWorker worker = new BatchStatusWorker();
        worker.objectMapper = new ObjectMapper();

        BatchDTO summary = worker.batchSummary(restTemplate, "http://bff/api/v1/batch", "b-1", "greenbank", "token-1");

        assertThat(summary).isNull();
        assertThat(BatchStatusWorker.successPercentage(summary)).isZero();
    }
}
