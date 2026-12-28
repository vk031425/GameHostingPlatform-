package org.gamehosting.platform.dto.game;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class ConfirmMediaUploadRequest {

    @NotNull(message = "Game ID is required")
    private UUID gameId;

    @NotBlank(message = "File key is required")
    private String fileKey;

    @NotBlank(message = "Media type is required")
    private String mediaType;
}