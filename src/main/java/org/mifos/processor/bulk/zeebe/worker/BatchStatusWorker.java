package org.mifos.processor.bulk.zeebe.worker;

import static org.mifos.processor.bulk.camel.config.CamelProperties.OPS_APP_ACCESS_TOKEN;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.BATCH_ID;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.COMPLETION_RATE;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.ERROR_CODE;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.ERROR_DESCRIPTION;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.RETRY;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.TENANT_ID;

import com.fasterxml.jackson.core.JsonProcessingException;
import java.time.Duration;
import java.util.Map;
import org.apache.camel.Exchange;
import org.apache.camel.support.DefaultExchange;
import org.mifos.processor.bulk.properties.OperationsAppProperties;
import org.mifos.processor.bulk.schema.BatchDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * The batchStatus task, which the bulk BPMN runs instead of batchAggregate when {@code config.batchAggregate.enable} is
 * false: the completion rate from the bff's batch summary.
 *
 * <p>
 * It had no {@code @Component}, so it was never created and nothing served the task: with batch aggregate off, every
 * batch waited there for ever. It also called the bff without a token, which is a 401 with bff authorization on
 * (PHEE-507). It takes the operations token the batch aggregate uses.
 * </p>
 */
@Component
public class BatchStatusWorker extends BaseWorker {

    @Autowired
    public OperationsAppProperties operationsAppProperties;

    private final RestTemplate restTemplate = restTemplate();

    @Override
    public void setup() {

        newWorker(Worker.BATCH_STATUS, ((client, job) -> {
            logger.info("Started batchStatusWorker");
            logger.debug("Job '{}' started from process '{}' with key {}", job.getType(), job.getBpmnProcessId(), job.getKey());

            Map<String, Object> variables = job.getVariablesAsMap();
            String batchId = (String) variables.get(BATCH_ID);
            String tenantId = (String) variables.get(TENANT_ID);
            // as AggregateWorker does: the BPMN's status loop reads retry (it was never set, so a batch below the
            // completion threshold hit "retry < maxStatusRetry" with retry null, an incident) and a failure completes
            // with the previous rate, so the loop's timer retries instead of three back-to-back job retries
            int retry = SendCallbackWorker.intVariable(variables, RETRY, 0);
            int completionRate = SendCallbackWorker.intVariable(variables, COMPLETION_RATE, 0);
            try {
                BatchDTO summary = batchSummary(restTemplate, operationsAppProperties.batchSummaryUrl(), batchId, tenantId,
                        accessToken(tenantId));
                completionRate = (int) successPercentage(summary);
            } catch (RuntimeException | JsonProcessingException e) {
                logger.error("Batch status check for {} failed: {}", batchId, e.toString());
                variables.put(ERROR_CODE, e instanceof HttpStatusCodeException http ? String.valueOf(http.getStatusCode().value()) : null);
                variables.put(ERROR_DESCRIPTION, "The batch status check failed: " + e.getClass().getSimpleName());
            }
            variables.put(COMPLETION_RATE, completionRate);
            variables.put(RETRY, retry + 1);
            client.newCompleteCommand(job.getKey()).variables(variables).send();
            logger.info("Completed batchStatusWorker");
        }));
    }

    private static RestTemplate restTemplate() {
        // a hung bff held the worker thread for ever
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(30));
        return new RestTemplate(requestFactory);
    }

    /** The operations token, from the route the batch aggregate uses (password grant, per tenant). */
    private String accessToken(String tenantId) {
        Exchange exchange = new DefaultExchange(camelContext);
        exchange.setProperty(TENANT_ID, tenantId);
        producerTemplate().send("direct:get-access-token", exchange);
        String token = exchange.getProperty(OPS_APP_ACCESS_TOKEN, String.class);
        if (token == null) {
            throw new IllegalStateException("Could not get an operations access token for tenant " + tenantId + " (HTTP "
                    + exchange.getIn().getHeader(Exchange.HTTP_RESPONSE_CODE) + ")", exchange.getException());
        }
        return token;
    }

    /** A summary without a total or a successful count is 0%, as an empty batch is. */
    static float successPercentage(BatchDTO batchDTO) {
        if (batchDTO == null || batchDTO.getTotal() == null || batchDTO.getTotal() == 0 || batchDTO.getSuccessful() == null) {
            return 0;
        }
        return ((float) batchDTO.getSuccessful() / batchDTO.getTotal()) * 100;
    }

    /** The bff's summary of the batch, or null if it doesn't have the batch yet. */
    BatchDTO batchSummary(RestTemplate restTemplate, String url, String batchId, String tenantId, String accessToken)
            throws JsonProcessingException {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Platform-TenantId", tenantId);
        headers.setBearerAuth(accessToken);
        // RestTemplate's default Accept for a String let the bff pick XML
        headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
        String finalUrl = UriComponentsBuilder.fromUriString(url).queryParam("batchId", batchId).toUriString();

        ResponseEntity<String> response;
        try {
            response = restTemplate.exchange(finalUrl, HttpMethod.GET, new HttpEntity<>(null, headers), String.class);
        } catch (HttpClientErrorException.NotFound e) {
            // the batch isn't in the operations database yet: 0%, as the aggregate route treats it
            return null;
        }
        MediaType contentType = response.getHeaders().getContentType();
        if (contentType == null || !MediaType.APPLICATION_JSON.isCompatibleWith(contentType)) {
            throw new IllegalStateException("The batch summary at " + finalUrl + " answered " + response.getStatusCode().value() + " with "
                    + contentType + ", not JSON");
        }
        BatchDTO batchDTO = objectMapper.readValue(response.getBody(), BatchDTO.class);
        logger.info("Batch summary for {}: {} of {} successful", batchId, batchDTO.getSuccessful(), batchDTO.getTotal());
        return batchDTO;
    }
}
