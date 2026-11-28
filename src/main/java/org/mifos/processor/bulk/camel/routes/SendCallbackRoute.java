package org.mifos.processor.bulk.camel.routes;

import static org.mifos.processor.bulk.camel.config.CamelProperties.CALLBACK_RESPONSE_CODE;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.BATCH_ID;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.CALLBACK;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.CALLBACK_RETRY;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.CALLBACK_SUCCESS;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.CLIENT_CORRELATION_ID;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.COMPLETION_RATE;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.ERROR_CODE;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.ERROR_DESCRIPTION;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.MAX_CALLBACK_RETRY;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.PHASES;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.InetAddress;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.apache.camel.Exchange;
import org.apache.camel.LoggingLevel;
import org.mifos.processor.bulk.schema.BatchCallbackDTO;
import org.mifos.processor.bulk.utility.CallbackUrls;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class SendCallbackRoute extends BaseRouteBuilder {

    /** Exchange property: "http" or "https", the checked callback URL's scheme; unset when there's no valid URL. */
    static final String CALLBACK_TARGET_SCHEME = "callbackTargetScheme";

    /** Exchange property: why the callback URL can't be used; unset when it can. */
    static final String CALLBACK_REJECTED = "callbackRejected";

    @Value("${callback.allowed-hosts:}")
    private String allowedHosts;

    @Value("${callback.block-local-addresses:true}")
    private boolean blockLocalAddresses;

    @Override
    @SuppressWarnings("unchecked")
    public void configure() throws Exception {
        Set<String> callbackHosts = CallbackUrls.parseAllowedHosts(allowedHosts);
        /**
         * Base route for kicking off callback. Performs below tasks. Sends Callback to the set url Checks of response
         * code is anything not 2xx then retries
         */

        from(RouteId.SEND_CALLBACK.getValue()).id(RouteId.SEND_CALLBACK.getValue()).log("Starting route " + RouteId.SEND_CALLBACK.name())
                .log("Sending callback for Batch Processing").setHeader(Exchange.HTTP_METHOD, constant("POST")).process(exchange -> {
                    String message = String.format("The Batch Aggregation API was complete with : %s",
                            exchange.getProperty(COMPLETION_RATE).toString());
                    // checked again here: a process started before this check existed, or by another route, may hold
                    // any
                    // value. The URL goes in CamelHttpUri for a fixed HTTP endpoint, never into an endpoint URI, so it
                    // can't name another Camel component (PHEE-515)
                    String callbackUrl = exchange.getProperty(CALLBACK, String.class);
                    exchange.removeProperty(CALLBACK_TARGET_SCHEME);
                    exchange.removeProperty(CALLBACK_REJECTED);
                    if (callbackUrl == null) {
                        exchange.setProperty(CALLBACK_REJECTED, "no callback URL");
                    } else {
                        try {
                            URI target = CallbackUrls.check(callbackUrl, callbackHosts);
                            if (blockLocalAddresses) {
                                CallbackUrls.checkAddress(target, InetAddress::getAllByName);
                            }
                            exchange.getIn().removeHeaders("CamelHttp*");
                            exchange.getIn().setHeader(Exchange.HTTP_URI, target.toString());
                            exchange.setProperty(CALLBACK_TARGET_SCHEME, target.getScheme().toLowerCase(Locale.ROOT));
                        } catch (IllegalArgumentException e) {
                            logger.error("Not sending the batch callback: {}", e.getMessage());
                            exchange.setProperty(CALLBACK_REJECTED, e.getMessage());
                        }
                    }
                    logger.info("Callback body: {}", message);
                    String batchId = exchange.getProperty(BATCH_ID, String.class);
                    String clientCorrelationId = exchange.getProperty(CLIENT_CORRELATION_ID, String.class);
                    BatchCallbackDTO batchCallbackDTO = new BatchCallbackDTO(clientCorrelationId, batchId, message);
                    ObjectMapper objectMapper = new ObjectMapper();
                    String jsonString = objectMapper.writeValueAsString(batchCallbackDTO);
                    exchange.getIn().setBody(jsonString);
                })
                // Send the callback if a URL is provided
                .choice().when(exchangeProperty(CALLBACK_TARGET_SCHEME).isNotNull()).setHeader(Exchange.HTTP_METHOD, constant("POST"))
                // the scheme is "http" or "https" (checked above), so this only ever picks one of the two HTTP
                // components
                .toD("${exchangeProperty." + CALLBACK_TARGET_SCHEME + "}://callback?throwExceptionOnFailure=false")
                .log(LoggingLevel.INFO, "Callback answered ${header.CamelHttpResponseCode}").otherwise()
                .log("Not sending the batch callback: no valid callback URL").end()
                // Check the response code (runs at route level regardless of URL presence)
                .choice().when(header(Exchange.HTTP_RESPONSE_CODE).regex("^2\\d{2}$"))
                .log(LoggingLevel.INFO, "Callback sending was successful").process(exchange -> {
                    List phases = exchange.getProperty(PHASES, List.class);
                    exchange.setProperty(CALLBACK_RESPONSE_CODE, exchange.getIn().getHeader(Exchange.HTTP_RESPONSE_CODE));
                    exchange.setProperty(CALLBACK_RETRY, 1);
                    exchange.setProperty(CALLBACK_SUCCESS, true);
                    eliminatePhases(exchange);
                }).otherwise().log(LoggingLevel.ERROR, "Callback request was unsuccessful").process(exchange -> {
                    String rejected = exchange.getProperty(CALLBACK_REJECTED, String.class);
                    if (rejected != null) {
                        // a URL that can't be sent to fails the same way on every retry: no retries, and the reason
                        // is the error
                        eliminatePhases(exchange);
                        exchange.setProperty(CALLBACK_RETRY, exchange.getProperty(MAX_CALLBACK_RETRY, Integer.class));
                        exchange.setProperty(CALLBACK_SUCCESS, false);
                        exchange.setProperty(ERROR_DESCRIPTION, "Callback not sent: " + rejected);
                        return;
                    }
                    int retry = exchange.getProperty(CALLBACK_RETRY, Integer.class);
                    int maxRetry = exchange.getProperty(MAX_CALLBACK_RETRY, Integer.class);
                    if (retry >= maxRetry) {
                        List<Integer> phases = exchange.getProperty(PHASES, List.class);
                        logger.info("Retry Exhausted, setting Callback as Failed");
                        eliminatePhases(exchange);
                        exchange.setProperty(CALLBACK_RESPONSE_CODE, exchange.getIn().getHeader(Exchange.HTTP_RESPONSE_CODE));
                        exchange.setProperty(CALLBACK_SUCCESS, false);
                        exchange.setProperty(ERROR_DESCRIPTION, callbackFailure(exchange));
                        exchange.setProperty(ERROR_CODE, exchange.getIn().getHeader(Exchange.HTTP_RESPONSE_CODE));
                    } else {
                        retry++;
                        logger.info("Retry Left {}, Setting Callback as Failed and Retrying...", (maxRetry - retry));
                        exchange.setProperty(CALLBACK_RETRY, retry);
                    }
                    exchange.setProperty(CALLBACK_RESPONSE_CODE, exchange.getIn().getHeader(Exchange.HTTP_RESPONSE_CODE));
                    exchange.setProperty(CALLBACK_SUCCESS, false);
                    exchange.setProperty(ERROR_DESCRIPTION, callbackFailure(exchange));
                    exchange.setProperty(ERROR_CODE, exchange.getIn().getHeader(Exchange.HTTP_RESPONSE_CODE));
                });
    }

    /**
     * The error to record for a failed callback: its status, not the target's response body. The body went into the
     * Zeebe variables (exported to Elasticsearch), so a callback URL pointed at an internal service read its answer
     * back (PHEE-515).
     */
    private static String callbackFailure(Exchange exchange) {
        Object status = exchange.getIn().getHeader(Exchange.HTTP_RESPONSE_CODE);
        return status == null ? "Callback failed: no HTTP response" : "Callback answered HTTP " + status;
    }

    @SuppressWarnings("unchecked")
    public void eliminatePhases(Exchange exchange) {
        List<Integer> phases = exchange.getProperty(PHASES, List.class);
        int completionRate = exchange.getProperty(COMPLETION_RATE, Integer.class);

        phases.removeIf(phase -> phase <= completionRate);

        exchange.setProperty(PHASES, phases);
    }

}
