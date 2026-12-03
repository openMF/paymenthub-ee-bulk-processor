package org.mifos.processor.bulk.utility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** PHEE-515: X-CallbackURL was used as a raw Camel endpoint URI. */
class CallbackUrlsTest {

    @Test
    void onlyAbsoluteHttpAndHttpsUrlsWithAHostAreAccepted() {
        assertThat(CallbackUrls.check("http://mock:8080/batches/1/callback", Set.of()).getHost()).isEqualTo("mock");
        assertThat(CallbackUrls.check(" https://bank.example/cb?x=1 ", Set.of()).getScheme()).isEqualTo("https");

        for (String bad : new String[] { "direct:start-batch-process-csv", "smtp://mail:25?to=a@b", "file:/etc", "ftp://h/x",
                "http:///nohost", "/relative/path", "http://user:pw@host/cb", "not a url", "" }) {
            assertThatThrownBy(() -> CallbackUrls.check(bad, Set.of())).as(bad).isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> CallbackUrls.check(null, Set.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anAllowListLimitsTheHosts() {
        Set<String> allowed = CallbackUrls.parseAllowedHosts(" Mock , bank.example,mock ,");

        assertThat(allowed).containsExactlyInAnyOrder("mock", "bank.example");
        assertThat(CallbackUrls.check("http://MOCK:8080/cb", allowed)).isNotNull();
        assertThatThrownBy(() -> CallbackUrls.check("http://internal-admin/cb", allowed)).hasMessageContaining("allowed-hosts");
        assertThat(CallbackUrls.parseAllowedHosts("")).isEmpty();
        assertThat(CallbackUrls.parseAllowedHosts(null)).isEmpty();
    }

    @Test
    void aPropertyPlaceholderInTheUrlIsRefused() {
        // camel-http resolves {{...}} in CamelHttpUri, so this would send a configured secret to the callback host
        assertThatThrownBy(() -> CallbackUrls.check("http://evil.example/?a={{operations-app.password}}", Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void localAddressesAreRefusedAndPrivateOnesAllowed() throws Exception {
        for (String local : new String[] { "127.0.0.1", "169.254.169.254", "0.0.0.0", "::1", "fe80::1", "224.0.0.1" }) {
            InetAddress address = InetAddress.getByName(local);
            assertThatThrownBy(() -> CallbackUrls.checkAddress(URI.create("http://cb.example/x"), host -> new InetAddress[] { address }))
                    .as(local).hasMessageContaining("local address");
        }
        InetAddress inCluster = InetAddress.getByName("10.43.12.7");
        CallbackUrls.checkAddress(URI.create("http://mock:8080/x"), host -> new InetAddress[] { inCluster });
        // one local address among several is enough to refuse
        assertThatThrownBy(() -> CallbackUrls.checkAddress(URI.create("http://cb.example/x"),
                host -> new InetAddress[] { inCluster, InetAddress.getByName("127.0.0.1") })).hasMessageContaining("local address");
        assertThatThrownBy(() -> CallbackUrls.checkAddress(URI.create("http://nowhere.invalid/x"), host -> {
            throw new UnknownHostException(host);
        })).hasMessageContaining("doesn't resolve");
    }
}
