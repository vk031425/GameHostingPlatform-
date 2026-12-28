package org.gamehosting.platform.repository.projection;

import java.math.BigDecimal;

public interface DeveloperGameStats {

    Long getTotalGames();

    Long getTotalViews();

    Long getTotalPlays();

    Long getTotalDownloads();

    BigDecimal getTotalRevenue();
}