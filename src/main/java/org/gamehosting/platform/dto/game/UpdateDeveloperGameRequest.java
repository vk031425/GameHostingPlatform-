package org.gamehosting.platform.dto.game;

import java.math.BigDecimal;
import java.util.List;

public record UpdateDeveloperGameRequest(
        String title,
        String shortDescription,
        String description,
        String trailerUrl,
        List<String> categories,
        Boolean isPremium,
        BigDecimal price
) {
}