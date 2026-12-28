package org.gamehosting.platform.repository;

import org.gamehosting.platform.entity.CommentLike;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CommentLikeRepository
        extends JpaRepository<CommentLike, Long> {

    Optional<CommentLike> findByComment_IdAndUser_Id(
            UUID commentId,
            UUID userId
    );

    boolean existsByComment_IdAndUser_Id(
            UUID commentId,
            UUID userId
    );

    long countByComment_Id(UUID commentId);

    void deleteByComment_IdAndUser_Id(UUID commentId, UUID userId);
}