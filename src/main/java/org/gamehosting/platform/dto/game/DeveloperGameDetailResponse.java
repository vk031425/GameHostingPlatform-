package org.gamehosting.platform.dto.game;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record DeveloperGameDetailResponse(
        UUID id,
        String title,
        String shortDescription,
        String description,
        String trailerUrl,
        List<String> categories,
        boolean isPremium,
        BigDecimal price,
        String version,
        String thumbnailUrl,
        List<String> screenshots,
        String distributionType
) {
}