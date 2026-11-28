package org.mifos.processor.bulk.utility;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The tenants this service is configured for ({@code tenants}, comma-separated), for checking a request's
 * {@code Platform-TenantId}. The check was commented out at every entry point, so an unknown tenant ran another
 * tenant's workflow, or failed later without naming the header (PHEE-515).
 */
@Component
public class Tenants {

    private final Set<String> configured;

    public Tenants(@Value("${tenants}") String commaSeparated) {
        // trimmed: the shipped list is "greenbank, bluebank, redbank"
        this.configured = Arrays.stream(commaSeparated.split(",")).map(String::trim).filter(t -> !t.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    /** Whether the tenant is one of the configured ones; false for a missing or blank one. */
    public boolean isConfigured(String tenant) {
        return tenant != null && configured.contains(tenant.trim());
    }
}
