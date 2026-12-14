package com.acme.order.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderResponse(
        Long id,
        Long customerId,
        String customerName,
        String customerEmail,
        BigDecimal totalAmount,
        String status,
        Instant createdAt
) {
}
