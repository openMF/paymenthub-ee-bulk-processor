package org.mifos.processor.bulk.connectors.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.FILE_NAME;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.camel.Exchange;
import org.apache.camel.impl.DefaultCamelContext;
import org.apache.camel.support.DefaultExchange;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mifos.processor.bulk.camel.routes.ProcessorStartRoute;
import org.springframework.test.util.ReflectionTestUtils;

/** What POST /batchtransactions answers for a file's currencies and rows (PHEE-529). */
class ValidateFileSyncResponseTest {

    private static final String HEADER = "id,request_id,payment_mode,payee_identifier_type,payee_identifier,amount,currency,note\n";

    @TempDir
    Path dir;

    @Test
    void aMixedCurrencyFileAnswers400() throws Exception {
        Exchange exchange = validate(HEADER + "0,r0,closedloop,MSISDN,0495822412,10,USD,x\n1,r1,closedloop,MSISDN,0495822413,5,KES,y\n");

        assertThat(exchange.getIn().getHeader(Exchange.HTTP_RESPONSE_CODE)).isEqualTo(400);
        assertThat(exchange.getIn().getBody(String.class)).contains("Mixed currencies").contains("KES, USD");
    }

    /** A row that doesn't parse used to fail later, unhandled, and the caller got 200 with an empty body. */
    @Test
    void aRowThatDoesntParseAnswers400() throws Exception {
        Exchange exchange = validate(HEADER + "0,r0,closedloop,MSISDN,0495822412,10,USD,rent, May\n");

        assertThat(exchange.getIn().getHeader(Exchange.HTTP_RESPONSE_CODE)).isEqualTo(400);
        assertThat(exchange.getIn().getBody(String.class)).contains("Invalid file structure").contains("Line 2");
    }

    @Test
    void aGoodFileAnswers200() throws Exception {
        Exchange exchange = validate(HEADER + "0,r0,closedloop,MSISDN,0495822412,10.50,USD,x\n");

        assertThat(exchange.getIn().getHeader(Exchange.HTTP_RESPONSE_CODE)).isEqualTo(200);
    }

    private Exchange validate(String content) throws Exception {
        Path path = dir.resolve("batch.csv");
        Files.writeString(path, content);
        // the real error and response writers; only the header check is stubbed
        ProcessorStartRoute route = spy(new ProcessorStartRoute());
        doReturn(true).when(route).verifyCsv(any(File.class));
        ProcessorStartRouteService service = new ProcessorStartRouteService();
        ReflectionTestUtils.setField(service, "processorStartRoute", route);
        ReflectionTestUtils.setField(service, "csvSize", 1_000_000);
        Exchange exchange = new DefaultExchange(new DefaultCamelContext());
        exchange.getIn().setHeader(FILE_NAME, path.toString());
        service.validateFileSyncResponse(exchange);
        return exchange;
    }
}
