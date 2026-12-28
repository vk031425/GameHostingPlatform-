package org.gamehosting.platform.dto.game;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record GameListResponse(
        @JsonProperty("_id")
        UUID id,

        String slug,
        String title,
        String thumbnailUrl,
        BigDecimal rating,
        long views,

        @JsonProperty("isPremium")
        boolean premium,

        List<String> categories
) {}