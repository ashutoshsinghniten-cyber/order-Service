package com.acme.order.contract;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What this service relies on from one provider service, checked against the provider's live
 * GET /contract (see the provider's ContractController).
 * <p>
 * Registered as a health indicator: if the provider renamed or removed a field this service uses,
 * moved an endpoint, or now expects request fields this service does not send, this service's
 * /actuator/health turns DOWN and lists each difference.
 */
public class ProviderContract implements HealthIndicator {

    /**
     * What one endpoint must look like.
     *
     * @param request  the exact request-body fields this service sends (empty for GET)
     * @param response the response fields this service reads (the provider may add more)
     */
    public record Expectation(Set<String> request, Set<String> response) {
        public static Expectation reads(String... responseFields) {
            return new Expectation(Set.of(), Set.of(responseFields));
        }

        public static Expectation sends(String... requestFields) {
            return new Expectation(Set.of(requestFields), Set.of());
        }
    }

    private final String provider;
    private final String baseUrl;
    private final RestTemplate restTemplate;
    private final Map<String, Expectation> expected;

    public ProviderContract(String provider, String baseUrl, RestTemplate restTemplate,
                            Map<String, Expectation> expected) {
        this.provider = provider;
        this.baseUrl = baseUrl;
        this.restTemplate = restTemplate;
        this.expected = expected;
    }

    public String provider() {
        return provider;
    }

    /** Every difference between what this service relies on and the provider's live contract. */
    public List<String> problems() {
        Map<String, Map<String, List<String>>> endpoints;
        try {
            endpoints = fetchEndpoints();
        } catch (RestClientException ex) {
            return List.of(provider + " is not reachable at " + baseUrl + " (" + ex.getClass().getSimpleName() + ")");
        }
        if (endpoints == null) {
            return List.of(provider + " does not publish GET /contract at " + baseUrl);
        }

        List<String> problems = new ArrayList<>();
        expected.forEach((endpoint, expectation) -> {
            Map<String, List<String>> actual = endpoints.get(endpoint);
            if (actual == null) {
                problems.add(endpoint + " no longer exists in " + provider + " (path or method changed)");
                return;
            }
            Set<String> response = new HashSet<>(actual.getOrDefault("response", List.of()));
            for (String field : expectation.response()) {
                if (!response.contains(field)) {
                    problems.add(endpoint + ": response field '" + field + "' is missing (renamed or removed)");
                }
            }
            Set<String> request = new HashSet<>(actual.getOrDefault("request", List.of()));
            for (String field : expectation.request()) {
                if (!request.contains(field)) {
                    problems.add(endpoint + ": request field '" + field + "' is no longer accepted (renamed or removed)");
                }
            }
            for (String field : request) {
                if (!expectation.request().contains(field)) {
                    problems.add(endpoint + ": " + provider + " now expects request field '" + field
                            + "' that this service does not send");
                }
            }
        });
        return problems;
    }

    /**
     * True only when the provider is reachable and the endpoint is gone from its contract.
     * Used after a failed call to tell "API changed" apart from an ordinary error.
     */
    public boolean endpointRemoved(String endpoint) {
        try {
            Map<String, Map<String, List<String>>> endpoints = fetchEndpoints();
            return endpoints != null && !endpoints.containsKey(endpoint);
        } catch (RestClientException ex) {
            return false;
        }
    }

    @Override
    public Health health() {
        List<String> problems = problems();
        if (problems.isEmpty()) {
            return Health.up().withDetail("provider", provider).withDetail("endpoints", expected.keySet()).build();
        }
        return Health.down().withDetail("provider", provider).withDetail("problems", problems).build();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Map<String, List<String>>> fetchEndpoints() {
        Map<String, Object> contract = restTemplate.getForObject(baseUrl + "/contract", Map.class);
        return contract == null ? null : (Map<String, Map<String, List<String>>>) contract.get("endpoints");
    }
}
