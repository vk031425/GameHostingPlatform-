
package org.gamehosting.platform.controller;

import lombok.RequiredArgsConstructor;

import org.gamehosting.platform.dto.game.GameSummaryResponse;
import org.gamehosting.platform.dto.user.UserOverviewResponse;
import org.gamehosting.platform.entity.UserGameCollection.CollectionType;
import org.gamehosting.platform.service.UserGameCollectionService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserGameCollectionController {

    private final UserGameCollectionService collectionService;

    @GetMapping("/favorites")
    public ResponseEntity<?> getFavorites(
            @AuthenticationPrincipal String userId
    ) {

        List<GameSummaryResponse> games =
                collectionService.getGames(
                        UUID.fromString(userId),
                        CollectionType.FAVORITE
                );

        return ResponseEntity.ok(Map.of("games", games));
    }

    @GetMapping("/wishlist")
    public ResponseEntity<?> getWishlist(
            @AuthenticationPrincipal String userId
    ) {

        List<GameSummaryResponse> games =
                collectionService.getGames(
                        UUID.fromString(userId),
                        CollectionType.WISHLIST
                );

        return ResponseEntity.ok(Map.of("games", games));
    }

    @GetMapping("/purchasedgames")
    public ResponseEntity<?> getPurchasedGames(
            @AuthenticationPrincipal String userId
    ) {

        List<GameSummaryResponse> games =
                collectionService.getGames(
                        UUID.fromString(userId),
                        CollectionType.PURCHASED
                );

        return ResponseEntity.ok(Map.of("games", games));
    }


    @PutMapping("/favorites/remove/{gameId}")
    public ResponseEntity<?> removeFavorite(
            @AuthenticationPrincipal String userId,
            @PathVariable UUID gameId
    ) {

        collectionService.removeGame(
                UUID.fromString(userId),
                gameId,
                CollectionType.FAVORITE
        );

        return ResponseEntity.ok(
                Map.of("success", true)
        );
    }

    @PutMapping("/wishlist/remove/{gameId}")
    public ResponseEntity<?> removeWishlist(
            @AuthenticationPrincipal String userId,
            @PathVariable UUID gameId
    ) {

        collectionService.removeGame(
                UUID.fromString(userId),
                gameId,
                CollectionType.WISHLIST
        );

        return ResponseEntity.ok(
                Map.of("success", true)
        );
    }


    @GetMapping("/overview")
    public ResponseEntity<?> getOverview(
            @AuthenticationPrincipal String userId
    ) {

        UserOverviewResponse overview =
                collectionService.getOverview(
                        UUID.fromString(userId)
                );

        return ResponseEntity.ok(overview);
    }


}
