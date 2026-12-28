package org.gamehosting.platform.dto.comment;

import java.util.UUID;

public record CommentUserResponse(
        UUID id,
        String username,
        String profilePicture
) {
}