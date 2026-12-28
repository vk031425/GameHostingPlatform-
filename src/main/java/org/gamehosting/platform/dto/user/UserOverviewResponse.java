
package org.gamehosting.platform.dto.user;

import lombok.AllArgsConstructor;
import lombok.Getter;

import org.gamehosting.platform.dto.game.GameSummaryResponse;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@AllArgsConstructor
public class UserOverviewResponse {

    private Stats stats;

    private List<GameSummaryResponse> recentlyPlayed;

    private List<GameSummaryResponse> favorites;

    private List<GameSummaryResponse> wishlist;

    @Getter
    @AllArgsConstructor
    public static class Stats {

        private long gamesPlayed;

        private long reviewsPosted;

        private long purchasedCount;

        private LocalDateTime joinedAt;
    }
}
