package org.gamehosting.platform.dto.game;

public record GameUploadUrlResponse(
        String uploadUrl,
        String fileKey
) {}