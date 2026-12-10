package org.mifos.processor.bulk.api.implementation;

import io.camunda.zeebe.client.api.command.ClientStatusException;
import io.grpc.Status;
import org.apache.camel.Exchange;
import org.apache.camel.ProducerTemplate;
import org.mifos.processor.bulk.schema.CamelApiResponse;
import org.mifos.processor.bulk.utility.Headers;
import org.mifos.processor.bulk.utility.SpringWrapperUtil;
import org.springframework.stereotype.Component;

/**
 * Starts a batch from a file already saved locally: the file, size, structure and row checks, then the batch itself
 * ({@code direct:post-batch-transactions}). Both upload endpoints go through it, so a file is checked the same way
 * whichever one it came in by (#180).
 */
@Component
class BatchIntakeSender {

    private final ProducerTemplate producerTemplate;

    BatchIntakeSender(ProducerTemplate producerTemplate) {
        this.producerTemplate = producerTemplate;
    }

    CamelApiResponse send(Headers headers) {
        Exchange exchange = SpringWrapperUtil.getDefaultWrappedExchange(producerTemplate.getCamelContext(), headers);
        exchange = producerTemplate.send("direct:post-batch-transactions", exchange);
        Exception cause = exchange.getProperty(Exchange.EXCEPTION_CAUGHT, Exception.class);
        if (cause instanceof ClientStatusException) {
            throw new ClientStatusException(Status.FAILED_PRECONDITION, cause);
        }
        int statusCode = exchange.getIn().getHeader(Exchange.HTTP_RESPONSE_CODE, Integer.class);
        return new CamelApiResponse(exchange.getIn().getBody(String.class), statusCode);
    }
}
