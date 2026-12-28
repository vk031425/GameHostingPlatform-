package org.gamehosting.platform.dto.game;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record GameDetailResponse(

        @JsonProperty("_id")
        UUID id,

        String title,
        String slug,
        String description,
        String shortDescription,

        String thumbnailUrl,
        String trailerUrl,

        GameDeveloperResponse developer,

        String distributionType,
        String buildFileKey,
        Long buildFileSize,
        LocalDateTime buildUploadedAt,
        String version,
        String webEntry,
        String systemRequirements,

        boolean isPremium,
        BigDecimal price,

        long views,
        BigDecimal rating,
        long plays,
        long downloads,
        BigDecimal revenue,
        long favoritesCount,

        String status,
        boolean isFeatured,
        boolean isTrending,

        List<GameCategoryResponse> categories,
        List<GameScreenshotResponse> screenshots,
        List<String> supportedOS,
        List<GameRatingResponse> userRatings,

        int userRating,

        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}