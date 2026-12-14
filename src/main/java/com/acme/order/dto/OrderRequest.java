package com.acme.order.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record OrderRequest(
        @NotNull Long customerId,
        @NotNull @DecimalMin("0.01") BigDecimal totalAmount
) {
}
