package org.mifos.processor.bulk.camel.routes;

import static org.mifos.processor.bulk.camel.config.CamelProperties.HEADER_PLATFORM_TENANT_ID;
import static org.mifos.processor.bulk.camel.config.CamelProperties.OPS_APP_ACCESS_TOKEN;
import static org.mifos.processor.bulk.zeebe.ZeebeVariables.TENANT_ID;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import org.apache.camel.Exchange;
import org.apache.camel.LoggingLevel;
import org.apache.camel.model.dataformat.JsonLibrary;
import org.springframework.stereotype.Component;

@Component
public class OperationsAuthRoute extends BaseRouteBuilder {

    @Override
    @SuppressWarnings("unchecked")
    public void configure() throws Exception {

        /**
         * Error handling route
         */
        from("direct:access-token-error").id("access-token-error").process(exchange -> {
            logger.error("Could not get an operations-app access token: HTTP {}", exchange.getIn().getHeader(Exchange.HTTP_RESPONSE_CODE));
        });

        /**
         * Save Access Token to AccessTokenStore
         */

        from("direct:access-token-save").id("access-token-save").unmarshal().json(JsonLibrary.Jackson, HashMap.class).process(exchange -> {
            // TODO: Figure out access token storage if required
            Map<String, Object> jsonObject = exchange.getIn().getBody(HashMap.class);
            exchange.setProperty(OPS_APP_ACCESS_TOKEN, jsonObject.get("access_token"));
            exchange.getIn().setBody(jsonObject.toString());
        });

        /**
         * Fetch Access Token from SLCB
         */
        getBaseExternalApiRequestRouteDefinition("access-token-fetch", HttpRequestMethod.POST)
                // A form-encoded body, not a query string: the URL (and so the credentials) ends up in access logs, and
                // the values were Simple expressions, so a password containing "${...}" was evaluated (PHEE-515)
                .setHeader(Exchange.CONTENT_TYPE, constant("application/x-www-form-urlencoded"))
                .setBody(exchange -> passwordGrantForm(operationsAppProperties.username(), operationsAppProperties.password()))
                .setHeader("Authorization",
                        constant(basicClientAuthorization(operationsAppProperties.clientId(), operationsAppProperties.clientSecret())))
                .setHeader(HEADER_PLATFORM_TENANT_ID, simple("${exchangeProperty." + TENANT_ID + "}"))
                // the non-200 branch below only runs if a non-2xx doesn't throw (PHEE-507)
                .toD(operationsAppProperties.authUrl() + "?bridgeEndpoint=true&throwExceptionOnFailure=false")
                // the body is the token: log the outcome only
                .log(LoggingLevel.INFO, "Access token request answered ${header.CamelHttpResponseCode}");

        /**
         * Access Token check validity and return value
         */
        from("direct:get-access-token").id("get-access-token").to("direct:access-token-fetch").choice()
                .when(header("CamelHttpResponseCode").isEqualTo("200")).log("Access Token Fetch Successful").to("direct:access-token-save")
                .otherwise().log("Access Token Fetch Unsuccessful").to("direct:access-token-error");
    }

    /** The password grant's form body, URL-encoded. */
    static String passwordGrantForm(String username, String password) {
        return "grant_type=password&username=" + URLEncoder.encode(username, StandardCharsets.UTF_8) + "&password="
                + URLEncoder.encode(password, StandardCharsets.UTF_8);
    }

    /** HTTP Basic for the OAuth client; the BFF's client is "client" with an empty secret by default. */
    static String basicClientAuthorization(String clientId, String clientSecret) {
        return "Basic " + Base64.getEncoder().encodeToString((clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
    }
}
