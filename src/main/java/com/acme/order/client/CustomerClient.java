package com.acme.order.client;

import com.acme.order.exception.CustomerNotFoundException;
import com.acme.order.exception.DownstreamServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Component
public class CustomerClient {

    private static final Logger log = LoggerFactory.getLogger(CustomerClient.class);

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public CustomerClient(RestTemplate restTemplate,
                          @Value("${clients.customer-service.base-url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    public CustomerDto getCustomer(Long customerId) {
        String url = baseUrl + "/api/v1/customers/" + customerId;
        log.info("Calling customer-service: GET {}", url);
        try {
            CustomerDto customer = restTemplate.getForObject(url, CustomerDto.class);
            if (customer == null) {
                throw new DownstreamServiceException("customer-service returned empty body for id=" + customerId);
            }
            return customer;
        } catch (HttpClientErrorException.NotFound ex) {
            log.warn("customer-service reported customer id={} not found", customerId);
            throw new CustomerNotFoundException("Customer not found: " + customerId);
        } catch (ResourceAccessException ex) {
            log.error("customer-service unreachable or timed out for id={}", customerId, ex);
            throw new DownstreamServiceException("customer-service is unavailable", ex);
        } catch (RestClientException ex) {
            log.error("customer-service call failed for id={}", customerId, ex);
            throw new DownstreamServiceException("customer-service call failed", ex);
        }
    }
}
