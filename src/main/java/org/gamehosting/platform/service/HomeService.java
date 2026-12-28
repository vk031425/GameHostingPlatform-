package org.gamehosting.platform.service;

import org.gamehosting.platform.dto.game.HomeGameResponse;
import org.gamehosting.platform.entity.Game;
import org.gamehosting.platform.repository.GameRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class HomeService {

    private final GameRepository gameRepository;

    @Transactional(readOnly = true)
    public List<HomeGameResponse> getFeaturedGames() {

        return gameRepository
                .findTop4ByStatusAndIsFeaturedTrueOrderByCreatedAtDesc("approved")
                .stream()
                .map(this::mapToHomeGameResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<HomeGameResponse> getTrendingGames() {

        return gameRepository
                .findTop4ByStatusOrderByViewsDesc("approved")
                .stream()
                .map(this::mapToHomeGameResponse)
                .toList();
    }

    private HomeGameResponse mapToHomeGameResponse(Game game) {

        return new HomeGameResponse(
                game.getId(),
                game.getSlug(),
                game.getTitle(),
                game.getThumbnailUrl(),
                game.getRating(),
                game.getViews(),
                game.isPremium()
        );
    }
}