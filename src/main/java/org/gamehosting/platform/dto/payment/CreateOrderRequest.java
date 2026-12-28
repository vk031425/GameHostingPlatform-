package org.gamehosting.platform.dto.payment;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateOrderRequest(
        @NotNull UUID gameId
) {}