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

        // Increment game's play count
        int gameUpdated = gameRepository.incrementPlays(gameId);

        if (gameUpdated == 0) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Game not found"
            );
        }

        // Increment user's gamesPlayed count
        int userUpdated = userRepository.incrementGamesPlayed(userId);

        if (userUpdated == 0) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found"
            );
        }

        // Add to recently played only if not already present
        boolean alreadyExists =
                userGameCollectionRepository
                        .existsByUser_IdAndGame_IdAndCollectionType(
                                userId,
                                gameId,
                                CollectionType.RECENTLY_PLAYED
                        );

        if (!alreadyExists) {

            User user = userRepository.getReferenceById(userId);
            Game game = gameRepository.getReferenceById(gameId);

            UserGameCollection collection = new UserGameCollection();

            collection.setUser(user);
            collection.setGame(game);
            collection.setCollectionType(CollectionType.RECENTLY_PLAYED);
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