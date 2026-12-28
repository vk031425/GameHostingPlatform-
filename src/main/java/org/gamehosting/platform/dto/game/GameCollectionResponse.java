package org.gamehosting.platform.dto.game;

import java.util.List;
import java.util.UUID;

public record GameCollectionResponse(
        List<UUID> favoriteGames,
        List<UUID> wishlist
) {}