package org.gamehosting.platform.dto.game;

import java.util.List;

public record PaginatedGamesResponse(
        List<GameListResponse> games,
        int currentPage,
        int totalPages,
        long total
) {}