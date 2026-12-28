package org.gamehosting.platform.dto.game;

import java.util.UUID;

public record GameDeveloperResponse(
        UUID id,
        String username,
        String fullName
) {}