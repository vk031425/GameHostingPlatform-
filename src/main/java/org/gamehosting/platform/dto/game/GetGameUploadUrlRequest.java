package org.gamehosting.platform.dto.game;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class GetGameUploadUrlRequest {

    @NotNull(message = "Game ID is required")
    private UUID gameId;

    @NotBlank(message = "Version is required")
    @Pattern(
            regexp = "^[a-zA-Z0-9._-]{1,50}$",
            message = "Invalid version format"
    )
    private String version;

    private String fileType;
}