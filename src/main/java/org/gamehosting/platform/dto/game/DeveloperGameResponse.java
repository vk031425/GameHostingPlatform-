package org.gamehosting.platform.dto.game;

import java.util.UUID;

public record DeveloperGameResponse(
        UUID id,
        String title,
        String slug,
        String thumbnailUrl,
        String version,
        String status,
        long views,
        long plays
) {
}