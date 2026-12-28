package org.gamehosting.platform.dto.game;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class GetMediaUploadUrlRequest {

    @NotNull(message = "Game ID is required")
    private UUID gameId;

    @NotBlank(message = "File type is required")
    private String fileType;

    @NotBlank(message = "Media type is required")
    private String mediaType;
}