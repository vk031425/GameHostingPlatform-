package org.gamehosting.platform.dto.payment;

public record CreateOrderResponse(
        String id,
        Long amount,
        String currency
) {}