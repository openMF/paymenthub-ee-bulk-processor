package org.mifos.processor.bulk.camel.routes;

import static org.mifos.processor.bulk.camel.config.CamelProperties.HEADER_REGISTERING_INSTITUTE_ID;
import static org.mifos.processor.bulk.camel.config.CamelProperties.OVERRIDE_HEADER;
import static org.mifos.processor.bulk.camel.config.CamelProperties.PAYEE_IDENTITY;
import static org.mifos.processor.bulk.camel.config.CamelProperties.PAYMENT_MODALITY;
import static org.mifos.processor.bulk.camel.config.CamelProperties.TRANSACTION_LIST;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.CALLBACK;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.PARTY_LOOKUP_FAILED;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.REGISTERING_INSTITUTION_ID;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.REQUEST_ID;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.apache.camel.Exchange;
import org.mifos.connector.common.identityaccountmapper.dto.AccountMapperRequestDTO;
import org.mifos.connector.common.identityaccountmapper.dto.BeneficiaryDTO;
import org.mifos.processor.bulk.properties.IdentityAccountMapperProperties;
import org.mifos.processor.bulk.schema.Transaction;
import org.mifos.processor.bulk.service.BatchAccountLookup;
import org.mifos.processor.bulk.service.FileProcessingRouteService;
import org.mifos.processor.bulk.service.FileRouteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
@SuppressWarnings("unchecked")
public class AccountLookupRoute extends BaseRouteBuilder {

    @Autowired
    private IdentityAccountMapperProperties identityAccountMapperProperties;

    @Override
    public void configure() throws Exception {
        from("direct:send-account-lookup").id("account-lookup").process(exchange -> {
            String callbackUrl = exchange.getProperty(CALLBACK, String.class);
            String registeringInstitutionId = exchange.getProperty(HEADER_REGISTERING_INSTITUTE_ID, String.class);
            exchange.getIn().setHeader(CALLBACK, callbackUrl);
            exchange.getIn().setHeader(HEADER_REGISTERING_INSTITUTE_ID, registeringInstitutionId);
            // The values come from the transfer request (payeeIdentity is the payee's partyIdentifier). They were put
            // into
            // a toD endpoint URI as they were, so a value could add Camel endpoint options (proxyAuthHost=..., #bean
            // references) or {{property}} placeholders, which pulled configured secrets into the request. They go in an
            // encoded query string for a fixed endpoint now (PHEE-515).
            exchange.getIn().setHeader(Exchange.HTTP_QUERY, accountLookupQuery(exchange.getProperty(PAYEE_IDENTITY, String.class),
                    exchange.getProperty(PAYMENT_MODALITY, String.class), exchange.getProperty("requestId", String.class)));
        }).setHeader(Exchange.HTTP_METHOD, constant("GET"))
                .to(identityAccountMapperProperties.hostname() + identityAccountMapperProperties.accountLookup())
                .log("API Response: ${body}");

        from(RouteId.ACCOUNT_LOOKUP.getValue()).id(RouteId.ACCOUNT_LOOKUP.getValue()).log("Starting route " + RouteId.ACCOUNT_LOOKUP.name())
                .process(exchange -> exchange.setProperty(OVERRIDE_HEADER, true)).bean(FileRouteService.class, "downloadFile")
                .bean(FileProcessingRouteService.class, "getTxnArray").bean(BatchAccountLookup.class, "doBatchAccountLookup")
                .bean(FileProcessingRouteService.class, "updateFile").bean(FileRouteService.class, "uploadFile").process(exchange -> {
                    exchange.setProperty(PARTY_LOOKUP_FAILED, false);
                });

        from("direct:batch-account-lookup").id("direct:batch-account-lookup").process(exchange -> {
            List<Transaction> transactionList = exchange.getProperty(TRANSACTION_LIST, List.class);
            HashMap<String, List<Transaction>> stringListHashMap = new HashMap<>();
            List<BeneficiaryDTO> beneficiaryDTOList = new ArrayList<>();
            logger.info("=== ACCOUNT LOOKUP ROUTE DEBUG ===");
            logger.info("Building beneficiary list from {} transactions", transactionList != null ? transactionList.size() : 0);
            transactionList.forEach(transaction -> {
                beneficiaryDTOList.add(new BeneficiaryDTO(transaction.getPayeeIdentifier(), "", "", ""));
            });
            String requestId = exchange.getProperty(REQUEST_ID, String.class);
            String callbackUrl = exchange.getProperty(CALLBACK, String.class);
            String registeringInstitutionId = exchange.getProperty(HEADER_REGISTERING_INSTITUTE_ID, String.class);
            logger.info("Request metadata - ID: {}, RegisteringInstitution: {}, Callback: {}", requestId, registeringInstitutionId,
                    callbackUrl);
            AccountMapperRequestDTO accountMapperRequestDTO = new AccountMapperRequestDTO(requestId, registeringInstitutionId,
                    beneficiaryDTOList);
            String requestBody = objectMapper.writeValueAsString(accountMapperRequestDTO);
            // the body lists every payee identity: its size only, as personal data stays out of the log (PHEE-515)
            logger.info("Request body to send to identity mapper: {} chars", requestBody.length());

            exchange.getIn().setHeader(CALLBACK, callbackUrl);
            exchange.getIn().setHeader(REGISTERING_INSTITUTION_ID, registeringInstitutionId);
            exchange.getIn().setHeader("Content-type", "application/json");
            exchange.getIn().setBody(requestBody);
        }).setHeader(Exchange.HTTP_METHOD, constant("POST"))
                .toD(identityAccountMapperProperties.hostname() + identityAccountMapperProperties.batchAccountLookup())
                .log("API Response: ${body}");

    }

    /** The account-lookup query string, each value URL-encoded. */
    static String accountLookupQuery(String payeeIdentity, String paymentModality, String requestId) {
        return PAYEE_IDENTITY + "=" + encode(payeeIdentity) + "&" + PAYMENT_MODALITY + "=" + encode(paymentModality) + "&requestId="
                + encode(requestId);
    }

    private static String encode(String value) {
        return value == null ? "" : URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
