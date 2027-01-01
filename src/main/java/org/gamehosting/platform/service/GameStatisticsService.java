package org.gamehosting.platform.service;

import lombok.RequiredArgsConstructor;
import org.gamehosting.platform.entity.Game;
import org.gamehosting.platform.entity.User;
import org.gamehosting.platform.entity.UserGameCollection;
import org.gamehosting.platform.entity.UserGameCollection.CollectionType;
import org.gamehosting.platform.repository.GameRepository;
import org.gamehosting.platform.repository.UserGameCollectionRepository;
import org.gamehosting.platform.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GameStatisticsService {

    private final GameRepository gameRepository;
    private final UserRepository userRepository;
    private final UserGameCollectionRepository userGameCollectionRepository;

    @Transactional
    public void countView(UUID gameId) {

        int updated = gameRepository.incrementViews(gameId);

        if (updated == 0) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Game not found"
            );
        }
    }

    @Transactional
    public void countPlay(UUID gameId, UUID userId) {

        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Game not found"
                ));

        game.setPlays(game.getPlays() + 1);

        // Update user-specific statistics only for logged-in users.
        if (userId != null) {

            userRepository.incrementGamesPlayed(userId);

            boolean alreadyExists =
                    userGameCollectionRepository
                            .existsByUser_IdAndGame_IdAndCollectionType(
                                    userId,
                                    gameId,
                                    UserGameCollection.CollectionType.RECENTLY_PLAYED
                            );

            if (alreadyExists) {
                userGameCollectionRepository
                        .deleteByUser_IdAndGame_IdAndCollectionType(
                                userId,
                                gameId,
                                UserGameCollection.CollectionType.RECENTLY_PLAYED
                        );
            }

            UserGameCollection collection = new UserGameCollection();
            collection.setUser(userRepository.getReferenceById(userId));
            collection.setGame(game);
            collection.setCollectionType(
                    UserGameCollection.CollectionType.RECENTLY_PLAYED
            );
            collection.setDisplayOrder(0);

            userGameCollectionRepository.save(collection);
        }
    }

    @Transactional
    public void countDownload(UUID gameId) {

        int updated = gameRepository.incrementDownloads(gameId);

        if (updated == 0) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Game not found"
            );
        }
    }
}