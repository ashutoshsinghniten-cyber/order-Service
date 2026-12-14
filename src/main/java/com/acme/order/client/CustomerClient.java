package com.acme.order.client;

import com.acme.order.contract.ContractConfig;
import com.acme.order.contract.ProviderContract;
import com.acme.order.exception.CustomerNotFoundException;
import com.acme.order.exception.DownstreamServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;

@Component
public class CustomerClient {

    private static final Logger log = LoggerFactory.getLogger(CustomerClient.class);

    private final RestTemplate restTemplate;
    private final String baseUrl;

    private final ProviderContract contract;

    public CustomerClient(RestTemplate restTemplate,
                          @Value("${clients.customer-service.base-url}") String baseUrl,
                          @Qualifier("customerServiceContract") ProviderContract contract) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
        this.contract = contract;
    }

    public CustomerDto getCustomer(Long customerId) {
        String url = baseUrl + "/api/v1/customers/" + customerId;
        log.info("Calling customer-service: GET {}", url);
        try {
            CustomerDto customer = restTemplate.getForObject(url, CustomerDto.class);
            if (customer == null) {
                throw new DownstreamServiceException("customer-service returned empty body for id=" + customerId);
            }
            requireFields(customer);
            return customer;
        } catch (HttpStatusCodeException ex) {
            if (contract.endpointRemoved(ContractConfig.CUSTOMER_BY_ID)) {
                log.error("customer-service API changed: {} no longer exists", ContractConfig.CUSTOMER_BY_ID);
                throw new DownstreamServiceException("customer-service API changed: "
                        + ContractConfig.CUSTOMER_BY_ID + " no longer exists", ex);
            }
            if (ex.getStatusCode().value() == 404) {
                log.warn("customer-service reported customer id={} not found", customerId);
                throw new CustomerNotFoundException("Customer not found: " + customerId);
            }
            log.error("customer-service call failed for id={}", customerId, ex);
            throw new DownstreamServiceException("customer-service call failed", ex);
        } catch (ResourceAccessException ex) {
            log.error("customer-service unreachable or timed out for id={}", customerId, ex);
            throw new DownstreamServiceException("customer-service is unavailable", ex);
        } catch (RestClientException ex) {
            log.error("customer-service call failed for id={}", customerId, ex);
            throw new DownstreamServiceException("customer-service call failed", ex);
        }
    }

    /** Fails loudly instead of storing nulls when customer-service renamed or removed a field we use. */
    private static void requireFields(CustomerDto customer) {
        List<String> missing = new ArrayList<>();
        if (customer.getId() == null) missing.add("id");
        if (customer.getFullName() == null) missing.add("fullName");
        if (customer.getEmail() == null) missing.add("email");
        if (!missing.isEmpty()) {
            log.error("customer-service contract changed: response has no {}", missing);
            throw new DownstreamServiceException("customer-service contract changed: response is missing " + missing);
        }
    }
}
