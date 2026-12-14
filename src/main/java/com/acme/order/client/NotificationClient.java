package com.acme.order.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Component
public class NotificationClient {

    private static final Logger log = LoggerFactory.getLogger(NotificationClient.class);

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public NotificationClient(RestTemplate restTemplate,
                              @Value("${clients.notification-service.base-url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    public void sendOrderConfirmation(SendNotificationRequest request) {
        String url = baseUrl + "/api/v1/notifications/send";
        log.info("Calling notification-service: POST {} (customerId={})", url, request.customerId());
        try {
            restTemplate.postForEntity(url, request, Void.class);
            log.info("Order confirmation dispatched for customerId={}", request.customerId());
        } catch (RestClientException ex) {
            // Notifications are best-effort: log and continue, do not fail the order.
            log.error("Failed to dispatch order confirmation for customerId={}", request.customerId(), ex);
        }
    }
}
