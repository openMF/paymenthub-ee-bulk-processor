package org.mifos.processor.bulk.zeebe.worker;

import static org.mifos.processor.bulk.zeebe.ZeebeVariables.BATCH_ID;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.CALLBACK;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.CALLBACK_SUCCESS;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.CLIENT_CORRELATION_ID;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.ERROR_CODE;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.ERROR_DESCRIPTION;

import java.util.HashMap;
import java.util.Map;
import org.apache.camel.Exchange;
import org.apache.camel.support.DefaultExchange;
import org.mifos.processor.bulk.camel.routes.RouteId;
import org.mifos.processor.bulk.camel.routes.SendCallbackRoute;
import org.springframework.stereotype.Component;

/**
 * Tells the client that its batch failed (PHEE-512): a batch that failed before its transfers (party lookup,
 * ordering, splitting, ...) ended without any callback. One attempt; the job always completes, so a failure to notify
 * never holds the failed batch's flow.
 */
@Component
public class SendFailureCallbackWorker extends BaseWorker {

    /** The message the client gets: "The batch failed", then the flow's errorCode and errorDescription when set. */
    static String failureMessage(Object errorCode, Object errorDescription) {
        StringBuilder message = new StringBuilder("The batch failed");
        if (errorCode != null && !String.valueOf(errorCode).isBlank()) {
            message.append(": ").append(errorCode);
            if (errorDescription != null && !String.valueOf(errorDescription).isBlank()) {
                message.append(" - ").append(errorDescription);
            }
        }
        return message.toString();
    }

    @Override
    public void setup() {
        newWorker(Worker.SEND_FAILURE_CALLBACK, (client, job) -> {
            Map<String, Object> variables = job.getVariablesAsMap();
            Exchange exchange = new DefaultExchange(camelContext);
            exchange.setProperty(CALLBACK, variables.get(CALLBACK));
            exchange.setProperty(BATCH_ID, variables.get(BATCH_ID));
            exchange.setProperty(CLIENT_CORRELATION_ID, variables.get(CLIENT_CORRELATION_ID));
            exchange.setProperty(SendCallbackRoute.FAILURE_MESSAGE,
                    failureMessage(variables.get(ERROR_CODE), variables.get(ERROR_DESCRIPTION)));
            sendToCamelRoute(RouteId.SEND_FAILURE_CALLBACK, exchange);

            Map<String, Object> result = new HashMap<>();
            boolean delivered = Boolean.TRUE.equals(exchange.getProperty(CALLBACK_SUCCESS, Boolean.class))
                    && exchange.getException() == null;
            result.put("failureCallbackSent", delivered);
            if (!delivered) {
                Object reason = exchange.getProperty(ERROR_DESCRIPTION) != null ? exchange.getProperty(ERROR_DESCRIPTION)
                        : exchange.getException() == null ? null : exchange.getException().getMessage();
                logger.warn("Failed batch {}: its callback wasn't delivered: {}", variables.get(BATCH_ID), reason);
            }
            client.newCompleteCommand(job.getKey()).variables(result).send();
        });
    }
}
