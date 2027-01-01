package org.gamehosting.platform.service;

import lombok.RequiredArgsConstructor;
import org.gamehosting.platform.dto.game.*;
import org.gamehosting.platform.entity.*;
import org.gamehosting.platform.repository.GameRepository;
import org.gamehosting.platform.repository.GameUserRatingRepository;
import org.gamehosting.platform.repository.UserGameCollectionRepository;
import org.gamehosting.platform.repository.UserRepository;
import org.gamehosting.platform.entity.UserGameCollection.CollectionType;
import org.gamehosting.platform.repository.projection.DeveloperGameStats;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GameService {

    private final GameRepository gameRepository;
    private final UserGameCollectionRepository userGameCollectionRepository;
    private final UserRepository userRepository;
    private final GameUserRatingRepository gameUserRatingRepository;

    @Transactional(readOnly = true)
    public GameDetailResponse getGameBySlug(
            String slug,
            UUID currentUserId
    ) {

        Game game = gameRepository.findBySlugAndStatus(slug, "approved")
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Game not found"
                        )
                );

        int userRating = 0;

        if (currentUserId != null) {
            userRating = game.getUserRatings()
                    .stream()
                    .filter(rating ->
                            rating.getUser().getId().equals(currentUserId)
                    )
                    .mapToInt(GameUserRating::getRating)
                    .findFirst()
                    .orElse(0);
        }

        GameDeveloperResponse developer =
                new GameDeveloperResponse(
                        game.getDeveloper().getId(),
                        game.getDeveloper().getUsername(),
                        game.getDeveloper().getFullName()
                );

        List<GameCategoryResponse> categories =
                game.getCategories()
                        .stream()
                        .map(category ->
                                new GameCategoryResponse(
                                        category.getId(),
                                        category.getCategory()
                                )
                        )
                        .toList();

        List<GameScreenshotResponse> screenshots =
                game.getScreenshots()
                        .stream()
                        .map(screenshot ->
                                new GameScreenshotResponse(
                                        screenshot.getId(),
                                        screenshot.getImageUrl(),
                                        screenshot.getDisplayOrder()
                                )
                        )
                        .toList();

        List<String> supportedOS =
                game.getSupportedOS()
                        .stream()
                        .map(os -> os.getOperatingSystem().name())
                        .toList();

        List<GameRatingResponse> userRatings =
                game.getUserRatings()
                        .stream()
                        .map(rating ->
                                new GameRatingResponse(
                                        rating.getUser().getId(),
                                        rating.getRating()
                                )
                        )
                        .toList();

        return new GameDetailResponse(
                game.getId(),
                game.getTitle(),
                game.getSlug(),
                game.getDescription(),
                game.getShortDescription(),

                game.getThumbnailUrl(),
                game.getTrailerUrl(),

                developer,

                game.getDistributionType(),
                game.getBuildFileKey(),
                game.getBuildFileSize(),
                game.getBuildUploadedAt(),
                game.getVersion(),
                game.getWebEntry(),
                game.getSystemRequirements(),

                game.isPremium(),
                game.getPrice(),

                game.getViews(),
                game.getRating(),
                game.getPlays(),
                game.getDownloads(),
                game.getRevenue(),
                game.getFavoritesCount(),

                game.getStatus(),
                game.isFeatured(),
                game.isTrending(),

                categories,
                screenshots,
                supportedOS,
                userRatings,

                userRating,

                game.getCreatedAt(),
                game.getUpdatedAt()
        );
    }

    @Transactional
    public List<UUID> toggleFavorite(UUID userId, UUID gameId) {

        // Lock the game row.
        // Concurrent favorite requests for this game must wait
        // until the current transaction completes.
        Game game = gameRepository.findByIdForUpdate(gameId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Game not found"
                        )
                );

        boolean exists = userGameCollectionRepository
                .existsByUser_IdAndGame_IdAndCollectionType(
                        userId,
                        gameId,
                        CollectionType.FAVORITE
                );

        if (exists) {

            // Remove favorite.
            userGameCollectionRepository
                    .deleteByUser_IdAndGame_IdAndCollectionType(
                            userId,
                            gameId,
                            CollectionType.FAVORITE
                    );

        } else {

            // Add favorite.
            UserGameCollection collection = new UserGameCollection();

            collection.setUser(userRepository.getReferenceById(userId));
            collection.setGame(game);
            collection.setCollectionType(CollectionType.FAVORITE);
            collection.setDisplayOrder(0);

            userGameCollectionRepository.save(collection);
        }

        // Make sure the insert/delete is executed before counting.
        userGameCollectionRepository.flush();

        // Recalculate the actual favorite count.
        long actualFavoritesCount =
                userGameCollectionRepository.countByGame_IdAndCollectionType(
                        gameId,
                        CollectionType.FAVORITE
                );

        // Update the game counter using the actual database count.
        game.setFavoritesCount(actualFavoritesCount);

        return getCollectionGameIds(
                userId,
                CollectionType.FAVORITE
        );
    }

    @Transactional
    public List<UUID> toggleWishlist(UUID userId, UUID gameId) {

        validateGameExists(gameId);

        boolean exists = userGameCollectionRepository
                .existsByUser_IdAndGame_IdAndCollectionType(
                        userId,
                        gameId,
                        CollectionType.WISHLIST
                );

        if (exists) {

            userGameCollectionRepository
                    .deleteByUser_IdAndGame_IdAndCollectionType(
                            userId,
                            gameId,
                            CollectionType.WISHLIST
                    );

        } else {

            UserGameCollection collection = new UserGameCollection();

            collection.setUser(userRepository.getReferenceById(userId));
            collection.setGame(gameRepository.getReferenceById(gameId));
            collection.setCollectionType(CollectionType.WISHLIST);
            collection.setDisplayOrder(0);

            userGameCollectionRepository.save(collection);
        }

        return getCollectionGameIds(userId, UserGameCollection.CollectionType.WISHLIST);
    }


    private void validateGameExists(UUID gameId) {

        if (!gameRepository.existsById(gameId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Game not found"
            );
        }
    }


    private List<UUID> getCollectionGameIds(
            UUID userId,
            CollectionType collectionType
    ) {
        return userGameCollectionRepository
                .findGameIdsByUserIdAndCollectionType(
                        userId,
                        collectionType
                );
    }

    @Transactional
    public Map<String, Object> rateGame(
            UUID gameId,
            UUID userId,
            RateGameRequest request
    ) {

        // Lock the game row to prevent concurrent first-time ratings.
        Game game = gameRepository.findByIdForUpdate(gameId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Game not found"
                        )
                );

        short newRating = request.getRating().shortValue();

        // Check whether this user has already rated this game.
        var existingRating =
                gameUserRatingRepository.findByGame_IdAndUser_Id(
                        gameId,
                        userId
                );

        if (existingRating.isPresent()) {

            // Existing rating: update it.
            GameUserRating rating = existingRating.get();
            rating.setRating(newRating);

        } else {

            // First-time rating: create a new record.
            GameUserRating rating = new GameUserRating();

            rating.setGame(game);
            rating.setUser(userRepository.getReferenceById(userId));
            rating.setRating(newRating);

            gameUserRatingRepository.save(rating);

            // Increment reviewsPosted only for first-time ratings.
            userRepository.incrementReviewsPosted(userId);
        }

        // Calculate the new average.
        Double average =
                gameUserRatingRepository.calculateAverageRating(gameId);

        BigDecimal newAverage = average == null
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(average)
                .setScale(1, RoundingMode.HALF_UP);

        game.setRating(newAverage);

        return Map.of(
                "rating", newAverage,
                "userRating", newRating
        );
    }

    @Transactional(readOnly = true)
    public PaginatedGamesResponse getGames(
            String category,
            String search,
            String sort,
            int page,
            int limit
    ) {

        // Validate pagination
        if (page < 1) {
            throw new IllegalArgumentException(
                    "Page must be greater than 0"
            );
        }

        if (limit < 1 || limit > 100) {
            throw new IllegalArgumentException(
                    "Limit must be between 1 and 100"
            );
        }

        // Normalize category
        if (category != null &&
                (category.isBlank() || category.equals("All"))) {
            category = null;
        }

        // Normalize search
        if (search == null || search.isBlank()) {
            search = "";
        }

        // Determine sorting
        Sort sorting;

        if ("popular".equalsIgnoreCase(sort)) {

            sorting = Sort.by(
                    Sort.Direction.DESC,
                    "views"
            );

        } else if ("toprated".equalsIgnoreCase(sort)) {

            sorting = Sort.by(
                    Sort.Direction.DESC,
                    "rating"
            );

        } else {

            sorting = Sort.by(
                    Sort.Direction.DESC,
                    "createdAt"
            );
        }

        // Create pagination request
        PageRequest pageable = PageRequest.of(
                page - 1,
                limit,
                sorting
        );

        // Fetch games
        Page<Game> gamePage =
                gameRepository.searchApprovedGames(
                        category,
                        search,
                        pageable
                );

        // Convert entities to DTOs
        List<GameListResponse> games =
                gamePage.getContent()
                        .stream()
                        .map(game -> new GameListResponse(
                                game.getId(),
                                game.getSlug(),
                                game.getTitle(),
                                game.getThumbnailUrl(),
                                game.getRating(),
                                game.getViews(),
                                game.isPremium(),

                                game.getCategories()
                                        .stream()
                                        .map(gameCategory ->
                                                gameCategory.getCategory()
                                        )
                                        .toList()
                        ))
                        .toList();

        return new PaginatedGamesResponse(
                games,
                gamePage.getNumber() + 1,
                gamePage.getTotalPages(),
                gamePage.getTotalElements()
        );
    }

    @Transactional
    public UUID createGame(UUID developerId, CreateGameRequest request) {

        User developer = userRepository.findById(developerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        String baseSlug = request.getTitle()
                .toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");

        if (baseSlug.isBlank()) {
            throw new IllegalArgumentException("Invalid game title");
        }

        String slug = baseSlug;
        int counter = 1;

        while (gameRepository.existsBySlug(slug)) {
            slug = baseSlug + "-" + counter;
            counter++;
        }

        Game game = new Game();

        game.setTitle(request.getTitle().trim());
        game.setSlug(slug);
        game.setDescription(
                request.getDescription() == null
                        ? ""
                        : request.getDescription()
        );
        game.setShortDescription(request.getShortDescription());
        game.setTrailerUrl(request.getTrailerUrl());

        game.setDeveloper(developer);

        game.setDistributionType(request.getDistributionType());
        game.setSystemRequirements(request.getSystemRequirements());
        game.setVersion(request.getVersion());

        game.setPremium(Boolean.TRUE.equals(request.getIsPremium()));

        game.setPrice(
                request.getPrice() == null
                        ? BigDecimal.ZERO
                        : request.getPrice()
        );

        game.setStatus("pending");

        // Add categories
        if (request.getCategories() != null) {

            for (String categoryName : request.getCategories()) {

                if (categoryName == null || categoryName.isBlank()) {
                    continue;
                }

                GameCategory category = new GameCategory();

                category.setGame(game);
                category.setCategory(categoryName.trim());

                game.getCategories().add(category);
            }
        }

        // Add supported operating systems
        if (request.getSupportedOS() != null) {

            for (String osName : request.getSupportedOS()) {

                if (osName == null || osName.isBlank()) {
                    continue;
                }

                try {
                    GameSupportedOS.OperatingSystem operatingSystem =
                            GameSupportedOS.OperatingSystem.valueOf(
                                    osName.trim()
                            );

                    GameSupportedOS supportedOS = new GameSupportedOS();

                    supportedOS.setGame(game);
                    supportedOS.setOperatingSystem(operatingSystem);

                    game.getSupportedOS().add(supportedOS);

                } catch (IllegalArgumentException exception) {
                    throw new IllegalArgumentException(
                            "Unsupported operating system: " + osName
                    );
                }
            }
        }

        Game savedGame = gameRepository.save(game);

        return savedGame.getId();
    }

    @Transactional(readOnly = true)
    public DeveloperOverviewResponse getDeveloperOverview(UUID developerId) {

        DeveloperGameStats stats =
                gameRepository.getDeveloperStats(developerId);

        Double averageRating =
                gameUserRatingRepository
                        .calculateDeveloperAverageRating(developerId);

        List<Game> recentGames = gameRepository
                .findByDeveloperIdOrderByCreatedAtDesc(
                        developerId,
                        PageRequest.of(0, 4)
                );

        List<DeveloperRecentGameResponse> recentGameResponses =
                recentGames.stream()
                        .map(game -> new DeveloperRecentGameResponse(
                                game.getId(),
                                game.getTitle(),
                                game.getSlug(),
                                game.getThumbnailUrl(),
                                game.getViews(),
                                game.getRating(),
                                game.isPremium()
                        ))
                        .toList();

        return new DeveloperOverviewResponse(
                stats.getTotalGames(),
                stats.getTotalViews(),
                stats.getTotalPlays(),
                stats.getTotalDownloads(),
                stats.getTotalRevenue(),
                averageRating != null ? averageRating : 0.0,
                recentGameResponses
        );
    }

    @Transactional(readOnly = true)
    public List<DeveloperGameResponse> getDeveloperGames(UUID developerId) {

        return gameRepository
                .findByDeveloperIdOrderByCreatedAtDesc(
                        developerId,
                        Pageable.unpaged()
                )
                .stream()
                .map(game -> new DeveloperGameResponse(
                        game.getId(),
                        game.getTitle(),
                        game.getSlug(),
                        game.getThumbnailUrl(),
                        game.getVersion(),
                        game.getStatus(),
                        game.getViews(),
                        game.getPlays()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public DeveloperGameDetailResponse getDeveloperGame(
            UUID developerId,
            UUID gameId
    ) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Game not found"
                        )
                );

        if (!game.getDeveloper().getId().equals(developerId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Not authorized"
            );
        }

        List<String> categories = game.getCategories()
                .stream()
                .map(GameCategory::getCategory)
                .toList();

        List<String> screenshots = game.getScreenshots()
                .stream()
                .map(GameScreenshot::getImageUrl)
                .toList();

        return new DeveloperGameDetailResponse(
                game.getId(),
                game.getTitle(),
                game.getShortDescription(),
                game.getDescription(),
                game.getTrailerUrl(),
                categories,
                game.isPremium(),
                game.getPrice(),
                game.getVersion(),
                game.getThumbnailUrl(),
                screenshots,
                game.getDistributionType()
        );
    }

    @Transactional
    public void updateDeveloperGame(
            UUID developerId,
            UUID gameId,
            UpdateDeveloperGameRequest request
    ) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Game not found"
                        )
                );

        if (!game.getDeveloper().getId().equals(developerId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Not authorized"
            );
        }

        // Update only supplied fields
        if (request.title() != null) {
            game.setTitle(request.title().trim());
        }

        if (request.shortDescription() != null) {
            game.setShortDescription(request.shortDescription());
        }

        if (request.description() != null) {
            game.setDescription(request.description());
        }

        if (request.trailerUrl() != null) {
            game.setTrailerUrl(request.trailerUrl());
        }

        if (request.isPremium() != null) {
            game.setPremium(request.isPremium());

            if (!request.isPremium()) {
                game.setPrice(BigDecimal.ZERO);
            } else if (request.price() != null) {
                game.setPrice(request.price());
            }
        } else if (request.price() != null && game.isPremium()) {
            game.setPrice(request.price());
        }

        // Replace categories only if supplied
        if (request.categories() != null) {

            game.getCategories().clear();

            for (String categoryName : request.categories()) {

                if (categoryName == null || categoryName.isBlank()) {
                    continue;
                }

                GameCategory category = new GameCategory();
                category.setCategory(categoryName.trim());
                category.setGame(game);

                game.getCategories().add(category);
            }
        }

        gameRepository.save(game);
    }
}