package com.virtualca.service.gst.compliance;

import com.virtualca.model.gst.GstComplianceEnvironment;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Resolves the appropriate GSP client for a given provider code and environment.
 * Rejects unsupported environments and unknown providers explicitly without silent fallback.
 */
@Service
public class GspProviderFactory {

    private final List<GspClient> clients;

    public GspProviderFactory(List<GspClient> clients) {
        this.clients = clients;
    }

    public GspClient getClient(String providerCode, GstComplianceEnvironment environment) {
        if (environment == null) {
            throw new IllegalArgumentException("Compliance environment is required");
        }
        if (environment != GstComplianceEnvironment.MOCK) {
            throw new UnsupportedOperationException(
                    "Live/Sandbox GSP HTTP integration for environment " + environment
                            + " is not enabled; only MOCK environment is operational.");
        }
        String normalized = (providerCode == null || providerCode.isBlank())
                ? MockGspClient.PROVIDER_CODE
                : providerCode.trim().toUpperCase();

        return clients.stream()
                .filter(c -> c.supports(normalized, environment))
                .findFirst()
                .orElseThrow(() -> new UnsupportedOperationException(
                        "Unsupported GSP provider '" + normalized + "' for environment " + environment
                                + "; silent fallback is disabled."));
    }
}
