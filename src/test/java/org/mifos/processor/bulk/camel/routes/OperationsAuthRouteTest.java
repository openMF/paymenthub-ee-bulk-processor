package org.mifos.processor.bulk.camel.routes;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

/** PHEE-515: the password grant put the credentials in a query string, as Simple expressions. */
class OperationsAuthRouteTest {

    @Test
    void theGrantIsAUrlEncodedFormAndSpecialCharactersAreNotInterpreted() {
        String form = OperationsAuthRoute.passwordGrantForm("ops user", "p&ss=${sys.user.home}%");

        assertThat(form).isEqualTo("grant_type=password&username=ops+user&password=p%26ss%3D%24%7Bsys.user.home%7D%25");
    }

    @Test
    void theClientIsSentAsBasicAuth() {
        String header = OperationsAuthRoute.basicClientAuthorization("client", "");

        assertThat(header).isEqualTo("Basic Y2xpZW50Og==");
        assertThat(new String(Base64.getDecoder().decode(OperationsAuthRoute.basicClientAuthorization("c", "s").substring(6)),
                StandardCharsets.UTF_8)).isEqualTo("c:s");
    }
}
