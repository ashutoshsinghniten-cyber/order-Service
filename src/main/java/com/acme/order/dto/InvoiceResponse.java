package com.acme.order.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record InvoiceResponse(
        Long orderId,
        Long customerId,
        String billedToName,
        String billedToEmail,
        BigDecimal amountDue,
        String status,
        Instant issuedAt
) {
}
