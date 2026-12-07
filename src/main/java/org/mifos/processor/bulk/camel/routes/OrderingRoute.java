package org.mifos.processor.bulk.camel.routes;

import static org.mifos.processor.bulk.camel.config.CamelProperties.OVERRIDE_HEADER;
import static org.mifos.processor.bulk.camel.config.CamelProperties.TRANSACTION_LIST;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.ORDERED_BY;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.ORDERING_FAILED;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.mifos.processor.bulk.properties.BatchFlowProperties;
import org.mifos.processor.bulk.schema.Transaction;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class OrderingRoute extends BaseRouteBuilder {

    private String orderingField;

    @Override
    @SuppressWarnings("unchecked")
    public void configure() {

        /**
         * Base route for kicking off ordering logic. Performs below tasks. 1. Downloads the csv form cloud. 2. Builds
         * the [Transaction] array using CsvMapper. 3. Re-order the array generated in step1 based on [orderingField].
         * 4. Update file with the updated data. 5. Uploads the updated file in cloud.
         */
        from(RouteId.ORDERING.getValue()).id(RouteId.ORDERING.getValue()).log("Starting route " + RouteId.ORDERING.name())
                .to("direct:download-file").to("direct:get-transaction-array").to("direct:order-data").to("direct:update-file")
                .to("direct:upload-file").process(exchange -> {
                    exchange.setProperty(ORDERING_FAILED, false);
                    exchange.setProperty(ORDERED_BY, orderingField);
                });

        // Groups the rows by [orderingField], keeping the order in which each value first appears. The loop it
        // replaces added to the list it was iterating, so the first new key threw ConcurrentModificationException and
        // every batch failed at ordering (PHEE-507).
        from("direct:order-data").id("direct:order-data").log("Starting route direct:order-data").process(exchange -> {
            List<Transaction> transactionList = exchange.getProperty(TRANSACTION_LIST, List.class);
            exchange.setProperty(TRANSACTION_LIST, order(transactionList, orderingField));
            // direct:update-file reads it, and an unset header was an NPE: the file keeps its header row
            exchange.setProperty(OVERRIDE_HEADER, true);
        });
    }

    /** The rows grouped by {@code field}, groups in order of first appearance, rows in their original order. */
    static List<Transaction> order(List<Transaction> transactions, String field) {
        Map<String, List<Transaction>> groups = transactions.stream().collect(
                Collectors.groupingBy(transaction -> String.valueOf(key(transaction, field)), LinkedHashMap::new, Collectors.toList()));
        List<Transaction> ordered = new ArrayList<>(transactions.size());
        groups.values().forEach(ordered::addAll);
        return ordered;
    }

    /**
     * The value to group by. ConfigurationValidator accepts the camelCase field names (paymentMode, requestId, ...),
     * but this matched snake_case ones, so every valid field but id, amount, currency and note fell through to the
     * payment mode. Both spellings are accepted now, for every field the validator allows.
     */
    private static Object key(Transaction transaction, String field) {
        return switch (field == null ? "" : field.replace("_", "").toLowerCase(java.util.Locale.ROOT)) {
            case "id" -> transaction.getId();
            case "requestid" -> transaction.getRequestId();
            case "accountnumber" -> transaction.getAccountNumber();
            case "amount" -> transaction.getAmount();
            case "currency" -> transaction.getCurrency();
            case "note" -> transaction.getNote();
            case "payeridentifiertype" -> transaction.getPayerIdentifierType();
            case "payeridentifier" -> transaction.getPayerIdentifier();
            case "payeeidentifiertype" -> transaction.getPayeeIdentifierType();
            case "payeeidentifier" -> transaction.getPayeeIdentifier();
            case "programshortcode" -> transaction.getProgramShortCode();
            case "cycle" -> transaction.getCycle();
            case "payeedfspid" -> transaction.getPayeeDfspId();
            case "batchid" -> transaction.getBatchId();
            default -> transaction.getPaymentMode();
        };
    }

    /** Settings from {@link BatchFlowProperties} (PHEE-547: these were {@code @Value} fields). */
    @Autowired
    void useBatchFlowProperties(BatchFlowProperties config) {
        this.orderingField = config.ordering().field();
    }
}
