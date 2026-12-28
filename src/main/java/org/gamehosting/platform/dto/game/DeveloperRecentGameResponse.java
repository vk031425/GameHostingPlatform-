package org.gamehosting.platform.dto.game;

import java.math.BigDecimal;
import java.util.UUID;

public record DeveloperRecentGameResponse(
        UUID id,
        String title,
        String slug,
        String thumbnailUrl,
        long views,
        BigDecimal rating,
        boolean isPremium
) {
}