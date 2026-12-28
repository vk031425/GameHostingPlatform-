package org.gamehosting.platform.dto.comment;

import jakarta.validation.constraints.Size;

public record ReportCommentRequest(

        @Size(max = 2000, message = "Report reason cannot exceed 2000 characters")
        String reason

) {}