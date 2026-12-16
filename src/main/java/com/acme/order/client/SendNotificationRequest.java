package com.acme.order.client;

/**
 * Payload sent to notification-service POST /api/v1/notifications/send.
 * The 'email' field name must match what notification-service expects.
 */
public record SendNotificationRequest(Long custoId, String email, String subject, String body) {
}
