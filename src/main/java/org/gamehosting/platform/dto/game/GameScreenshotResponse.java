package org.gamehosting.platform.dto.game;

public record GameScreenshotResponse(
        Long id,
        String imageUrl,
        int displayOrder
) {}