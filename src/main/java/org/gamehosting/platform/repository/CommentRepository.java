package org.gamehosting.platform.repository;

import org.gamehosting.platform.entity.Comment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CommentRepository extends JpaRepository<Comment, UUID> {

    List<Comment> findByGameIdAndParentIsNullAndIsDeletedFalseOrderByCreatedAtDesc(
            UUID gameId
    );

    List<Comment> findByParentIdAndIsDeletedFalseOrderByCreatedAtAsc(
            UUID parentId
    );

    List<Comment> findByUserIdAndIsDeletedFalseOrderByCreatedAtDesc(
            UUID userId
    );

    long countByGameIdAndIsDeletedFalse(UUID gameId);

    // Fetch all comments and replies for a game
    @EntityGraph(attributePaths = {
            "user",
            "likes",
            "likes.user"
    })
    List<Comment> findByGame_IdOrderByCreatedAtDesc(UUID gameId);

    @EntityGraph(attributePaths = {"game"})
    Optional<Comment> findWithGameById(UUID id);

    @EntityGraph(attributePaths = {"user", "likes", "likes.user"})
    Optional<Comment> findWithDetailsById(UUID id);
}