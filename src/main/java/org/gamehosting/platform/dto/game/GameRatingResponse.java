package org.gamehosting.platform.dto.game;

import java.util.UUID;

public record GameRatingResponse(
        UUID userId,
        short rating
) {}