package org.gamehosting.platform.dto.game;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record GetWebUploadUrlRequest(

        @NotNull
        UUID gameId,

        @NotBlank
        @Size(max = 500)
        String filePath,

        String fileType
) {
}