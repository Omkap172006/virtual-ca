package com.virtualca.service.gst.compliance;

import com.virtualca.model.gst.GstComplianceEnvironment;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Resolves the appropriate GSP client for a given provider code and environment.
 * In Stage 12B, only the deterministic MOCK environment/provider is active.
 */
@Service
public class GspProviderFactory {

    private final Map<String, GspClient> clientsByCode;

    public GspProviderFactory(List<GspClient> clients) {
        this.clientsByCode = clients.stream()
                .collect(Collectors.toMap(
                        c -> c.getProviderCode().toUpperCase(),
                        Function.identity(),
                        (a, b) -> a
                ));
    }

    public GspClient getClient(String providerCode, GstComplianceEnvironment environment) {
        if (environment != GstComplianceEnvironment.MOCK) {
            throw new UnsupportedOperationException(
                    "Live/Sandbox GSP HTTP integration for environment " + environment
                            + " is not enabled in Stage 12B; use MOCK environment.");
        }
        String normalized = (providerCode == null || providerCode.isBlank())
                ? MockGspClient.PROVIDER_CODE
                : providerCode.trim().toUpperCase();
        GspClient client = clientsByCode.get(normalized);
        if (client == null && MockGspClient.PROVIDER_CODE.equals(normalized)) {
            throw new IllegalStateException("MockGspClient bean is not registered");
        }
        if (client == null) {
            // In MOCK environment, fall back to MockGspClient for any configured provider code
            GspClient mock = clientsByCode.get(MockGspClient.PROVIDER_CODE);
            if (mock == null) {
                throw new IllegalStateException("No GSP client available for provider " + normalized);
            }
            return mock;
        }
        return client;
    }
}
