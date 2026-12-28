package org.gamehosting.platform.repository;

import org.gamehosting.platform.entity.CommentReport;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentReportRepository
        extends JpaRepository<CommentReport, Long> {

    boolean existsByComment_IdAndUser_Id(
            java.util.UUID commentId,
            java.util.UUID userId
    );
}