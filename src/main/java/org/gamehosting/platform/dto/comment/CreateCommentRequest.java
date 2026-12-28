package org.gamehosting.platform.dto.comment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateCommentRequest(

        @NotBlank(message = "Comment cannot be empty")
        @Size(max = 500, message = "Comment cannot exceed 500 characters")
        String content,

        UUID parentId

) {}