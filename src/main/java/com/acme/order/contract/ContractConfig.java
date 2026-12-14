package com.acme.order.contract;

import com.acme.order.contract.ProviderContract.Expectation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Everything order-service relies on from other services. Keep in step with the clients:
 * CustomerClient reads id, fullName, email; NotificationClient sends SendNotificationRequest.
 * Health keys: customerServiceContract, notificationServiceContract.
 */
@Configuration
public class ContractConfig {

    public static final String CUSTOMER_BY_ID = "GET /api/v1/customers/{id}";
    public static final String SEND_NOTIFICATION = "POST /api/v1/notifications/send";

    @Bean
    public ProviderContract customerServiceContract(RestTemplate restTemplate,
                                                    @Value("${clients.customer-service.base-url}") String baseUrl) {
        return new ProviderContract("customer-service", baseUrl, restTemplate, Map.of(
                CUSTOMER_BY_ID, Expectation.reads("id", "fullName", "email")));
    }

    @Bean
    public ProviderContract notificationServiceContract(RestTemplate restTemplate,
                                                        @Value("${clients.notification-service.base-url}") String baseUrl) {
        return new ProviderContract("notification-service", baseUrl, restTemplate, Map.of(
                SEND_NOTIFICATION, Expectation.sends("customerId", "email", "subject", "body")));
    }
}
