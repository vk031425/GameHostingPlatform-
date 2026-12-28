
package org.gamehosting.platform.service;

import lombok.RequiredArgsConstructor;

import org.gamehosting.platform.dto.game.GameSummaryResponse;
import org.gamehosting.platform.entity.Game;
import org.gamehosting.platform.entity.User;
import org.gamehosting.platform.entity.UserGameCollection;
import org.gamehosting.platform.entity.UserGameCollection.CollectionType;
import org.gamehosting.platform.repository.UserGameCollectionRepository;

import org.gamehosting.platform.repository.UserRepository;
import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;
import org.gamehosting.platform.dto.user.UserOverviewResponse;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserGameCollectionService {

    private final UserGameCollectionRepository collectionRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<GameSummaryResponse> getGames(
            UUID userId,
            CollectionType collectionType
    ) {

        List<UserGameCollection> collections =
                collectionRepository
                        .findByUser_IdAndCollectionTypeAndGame_StatusOrderByGame_CreatedAtDesc(
                                userId,
                                collectionType,
                                "approved"
                        );

        return collections.stream()
                .map(collection -> mapToResponse(collection.getGame()))
                .toList();
    }

    private GameSummaryResponse mapToResponse(Game game) {

        return new GameSummaryResponse(
                game.getId(),
                game.getSlug(),
                game.getTitle(),
                game.getThumbnailUrl(),
                game.getRating(),
                game.getViews(),
                game.isPremium()
        );
    }


    @Transactional
    public void removeGame(
            UUID userId,
            UUID gameId,
            CollectionType collectionType
    ) {
        collectionRepository.deleteByUser_IdAndGame_IdAndCollectionType(
                userId,
                gameId,
                collectionType
        );
    }


    @Transactional(readOnly = true)
    public UserOverviewResponse getOverview(UUID userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(AuthService.UserNotFoundException::new);

        long purchasedCount =
                collectionRepository.countByUser_IdAndCollectionType(
                        userId,
                        CollectionType.PURCHASED
                );

        List<GameSummaryResponse> recentlyPlayed =
                getLimitedGames(
                        userId,
                        CollectionType.RECENTLY_PLAYED,
                        org.springframework.data.domain.Sort.by(
                                org.springframework.data.domain.Sort.Direction.DESC,
                                "game.createdAt"
                        )
                );

        List<GameSummaryResponse> favorites =
                getLimitedGames(
                        userId,
                        CollectionType.FAVORITE,
                        org.springframework.data.domain.Sort.by(
                                org.springframework.data.domain.Sort.Direction.ASC,
                                "displayOrder"
                        )
                );

        List<GameSummaryResponse> wishlist =
                getLimitedGames(
                        userId,
                        CollectionType.WISHLIST,
                        org.springframework.data.domain.Sort.by(
                                org.springframework.data.domain.Sort.Direction.ASC,
                                "displayOrder"
                        )
                );

        UserOverviewResponse.Stats stats =
                new UserOverviewResponse.Stats(
                        user.getGamesPlayed(),
                        user.getReviewsPosted(),
                        purchasedCount,
                        user.getCreatedAt()
                );

        return new UserOverviewResponse(
                stats,
                recentlyPlayed,
                favorites,
                wishlist
        );
    }

    private List<GameSummaryResponse> getLimitedGames(
            UUID userId,
            CollectionType collectionType,
            org.springframework.data.domain.Sort sort
    ) {

        var pageable = org.springframework.data.domain.PageRequest.of(
                0,
                5,
                sort
        );

        return collectionRepository
                .findByUser_IdAndCollectionTypeAndGame_Status(
                        userId,
                        collectionType,
                        "approved",
                        pageable
                )
                .stream()
                .map(collection -> mapToResponse(collection.getGame()))
                .toList();
    }


}
