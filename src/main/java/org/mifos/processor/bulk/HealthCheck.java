package org.mifos.processor.bulk;

import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;
import org.springframework.stereotype.Component;

/**
 * The Camel REST server's root answers 200.
 *
 * <p>
 * This class also held {@code GET /channel/bulk/transfer/{fileName}}, which read any named file from the bucket and
 * published every row to the GSMA and SLCB Kafka topics, where they start payment workflows. It had no authentication,
 * logged every transaction in full, and nothing called it, so it is removed (PHEE-515).
 * </p>
 */
@Component
public class HealthCheck extends RouteBuilder {

    @Override
    public void configure() {
        from("rest:GET:/").setHeader(Exchange.HTTP_RESPONSE_CODE, constant(200)).setBody(constant(""));
    }
}
