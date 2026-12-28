package org.gamehosting.platform.dto.game;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ConfirmWebUploadRequest(
        @NotNull UUID gameId
) {
}