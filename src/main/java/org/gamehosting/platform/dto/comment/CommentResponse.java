package org.gamehosting.platform.dto.comment;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record CommentResponse(
        UUID id,
        UUID gameId,
        CommentUserResponse user,
        UUID parentId,
        String content,
        List<UUID> likes,
        boolean isEdited,
        boolean isDeleted,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}