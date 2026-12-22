package com.acme.order.client;

/**
 * Payload sent to product-service POST /api/v1/products/{id}/reserve.
 * Field names must match what product-service expects.
 */
public record ReserveStockRequest(Long customerId, Integer quantity) {
}
