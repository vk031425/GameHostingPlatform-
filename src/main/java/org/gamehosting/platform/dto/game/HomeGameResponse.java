package org.gamehosting.platform.dto.game;

import java.math.BigDecimal;
import java.util.UUID;

public record HomeGameResponse(
        UUID id,
        String slug,
        String title,
        String thumbnailUrl,
        BigDecimal rating,
        long views,
        boolean isPremium
) {
}