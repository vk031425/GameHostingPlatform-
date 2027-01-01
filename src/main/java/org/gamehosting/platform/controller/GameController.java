package org.gamehosting.platform.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.gamehosting.platform.dto.game.PaginatedGamesResponse;
import org.gamehosting.platform.dto.game.RateGameRequest;
import org.gamehosting.platform.service.GameService;
import org.gamehosting.platform.service.GameStatisticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/games")
@RequiredArgsConstructor
public class GameController {

    private final GameService gameService;
    private final GameStatisticsService gameStatisticsService;

    // GET /games/:slug
    @GetMapping("/{slug}")
    public ResponseEntity<?> getGame(
            @PathVariable String slug,
            Authentication authentication
    ) {

        UUID currentUserId = null;

        // Check whether this is a real authenticated user
        if (authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {

            String userId = authentication.getName();
            currentUserId = UUID.fromString(userId);
        }

        return ResponseEntity.ok(
                gameService.getGameBySlug(slug, currentUserId)
        );
    }

    // POST /games/:id/view
    @PostMapping("/{id}/view")
    public ResponseEntity<?> countView(@PathVariable UUID id) {

        gameStatisticsService.countView(id);

        return ResponseEntity.ok(
                Map.of("message", "View counted")
        );
    }

    // POST /games/:id/play
    @PostMapping("/{id}/play")
    public ResponseEntity<Void> countPlay(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        UUID userId = null;

        if (authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {

            userId = UUID.fromString(authentication.getName());
        }

        gameStatisticsService.countPlay(id, userId);

        return ResponseEntity.ok().build();
    }


    // POST /games/:id/download
    @PostMapping("/{id}/download")
    public ResponseEntity<?> countDownload(
            @PathVariable UUID id
    ) {

        gameStatisticsService.countDownload(id);

        return ResponseEntity.ok(
                Map.of("message", "download counted")
        );
    }

    // POST /games/:id/favorite
    @PostMapping("/{id}/favorite")
    public ResponseEntity<?> toggleFavorite(
            @PathVariable UUID id,
            @AuthenticationPrincipal String userId
    ) {

        List<UUID> favoriteGames = gameService.toggleFavorite(
                UUID.fromString(userId),
                id
        );

        return ResponseEntity.ok(
                Map.of("favoriteGames", favoriteGames)
        );
    }


    // POST /games/:id/wishlist
    @PostMapping("/{id}/wishlist")
    public ResponseEntity<?> toggleWishlist(
            @PathVariable UUID id,
            @AuthenticationPrincipal String userId
    ) {

        List<UUID> wishlist = gameService.toggleWishlist(
                UUID.fromString(userId),
                id
        );

        return ResponseEntity.ok(
                Map.of("wishlist", wishlist)
        );
    }

    // POST /games/:id/rate
    @PostMapping("/{id}/rate")
    public ResponseEntity<?> rateGame(
            @PathVariable UUID id,
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody RateGameRequest request
    ) {

        return ResponseEntity.ok(
                gameService.rateGame(
                        id,
                        UUID.fromString(userId),
                        request
                )
        );
    }

    // GET /games
    @GetMapping
    public ResponseEntity<PaginatedGamesResponse> getGames(

            @RequestParam(required = false)
            String category,

            @RequestParam(required = false)
            String search,

            @RequestParam(required = false)
            String sort,

            @RequestParam(defaultValue = "1")
            int page,

            @RequestParam(defaultValue = "12")
            int limit
    ) {

        System.out.println("========== GET GAMES CONTROLLER REACHED ==========");

        return ResponseEntity.ok(
                gameService.getGames(
                        category,
                        search,
                        sort,
                        page,
                        limit
                )
        );
    }
}