package org.gamehosting.platform.dto.game;

import java.math.BigDecimal;
import java.util.List;

public record DeveloperOverviewResponse(
        long totalGames,
        long totalViews,
        long totalPlays,
        long totalDownloads,
        BigDecimal totalRevenue,
        double avgRating,
        List<DeveloperRecentGameResponse> recentGames
) {
}