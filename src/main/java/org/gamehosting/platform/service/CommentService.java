package org.gamehosting.platform.service;

import jakarta.persistence.EntityNotFoundException;
import org.gamehosting.platform.dto.comment.*;
import org.gamehosting.platform.entity.*;
import org.gamehosting.platform.repository.*;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CommentService {

    private final CommentRepository commentRepository;
    private final GameRepository gameRepository;
    private final UserRepository userRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final CommentReportRepository commentReportRepository;

    @Transactional(readOnly = true)
    public List<CommentResponse> getGameComments(UUID gameId) {

        return commentRepository
                .findByGame_IdOrderByCreatedAtDesc(gameId)
                .stream()
                .map(this::mapToCommentResponse)
                .toList();
    }

    private CommentResponse mapToCommentResponse(Comment comment) {

        CommentUserResponse userResponse =
                new CommentUserResponse(
                        comment.getUser().getId(),
                        comment.getUser().getUsername(),
                        comment.getUser().getProfilePicture()
                );

        List<UUID> likes = comment.getLikes()
                .stream()
                .map(like -> like.getUser().getId())
                .toList();

        return new CommentResponse(
                comment.getId(),
                comment.getGame().getId(),
                userResponse,
                comment.getParent() != null
                        ? comment.getParent().getId()
                        : null,
                comment.getContent(),
                likes,
                comment.isEdited(),
                comment.isDeleted(),
                comment.getCreatedAt(),
                comment.getUpdatedAt()
        );
    }

    @Transactional
    public CommentResponse createComment(
            UUID gameId,
            UUID userId,
            CreateCommentRequest request
    ) {
        // 1. Find the game
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Game not found"));

        // 2. Find the user
        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found"));

        // 3. Create the comment
        Comment comment = new Comment();
        comment.setGame(game);
        comment.setUser(user);
        comment.setContent(request.content().trim());

        // 4. Handle replies
        if (request.parentId() != null) {

            Comment parent = commentRepository.findWithGameById(request.parentId())
                    .orElseThrow(() ->
                            new EntityNotFoundException("Parent comment not found"));

            // A reply must belong to the same game
            if (!parent.getGame().getId().equals(gameId)) {
                throw new IllegalArgumentException(
                        "Parent comment does not belong to this game"
                );
            }

            comment.setParent(parent);
        }

        // 5. Save
        Comment savedComment = commentRepository.save(comment);

        // 6. Return response
        return new CommentResponse(
                savedComment.getId(),
                gameId,
                new CommentUserResponse(
                        user.getId(),
                        user.getUsername(),
                        user.getProfilePicture()
                ),
                request.parentId(),
                savedComment.getContent(),
                List.of(),
                false,
                false,
                savedComment.getCreatedAt(),
                savedComment.getUpdatedAt()
        );
    }

    @Transactional
    public CommentLikeResponse toggleLike(UUID commentId, UUID userId) {

        // 1. Check whether the comment exists
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Comment not found"));

        // 2. Check whether the user already liked it
        Optional<CommentLike> existingLike =
                commentLikeRepository.findByComment_IdAndUser_Id(
                        commentId,
                        userId
                );

        if (existingLike.isPresent()) {

            // Unlike
            commentLikeRepository.delete(existingLike.get());

        } else {

            // Like
            User user = userRepository.findById(userId)
                    .orElseThrow(() ->
                            new EntityNotFoundException("User not found"));

            CommentLike like = new CommentLike();
            like.setComment(comment);
            like.setUser(user);

            commentLikeRepository.save(like);
        }

        // 3. Get updated count
        long likes = commentLikeRepository.countByComment_Id(commentId);

        return new CommentLikeResponse(likes);
    }

    @Transactional
    public CommentResponse updateComment(
            UUID commentId,
            UUID userId,
            UpdateCommentRequest request
    ) {
        // 1. Find comment
        Comment comment = commentRepository.findWithDetailsById(commentId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Comment not found"));

        // 2. Verify ownership
        if (!comment.getUser().getId().equals(userId)) {
            throw new AccessDeniedException(
                    "You can only edit your own comments"
            );
        }

        // 3. Prevent editing deleted comments
        if (comment.isDeleted()) {
            throw new IllegalStateException(
                    "Deleted comments cannot be edited"
            );
        }

        // 4. Update content
        comment.setContent(request.content().trim());
        comment.setEdited(true);

        // 5. Save
        Comment updatedComment = commentRepository.save(comment);

        // 6. Map response
        List<UUID> likes = updatedComment.getLikes()
                .stream()
                .map(like -> like.getUser().getId())
                .toList();

        return new CommentResponse(
                updatedComment.getId(),
                updatedComment.getGame().getId(),
                new CommentUserResponse(
                        updatedComment.getUser().getId(),
                        updatedComment.getUser().getUsername(),
                        updatedComment.getUser().getProfilePicture()
                ),
                updatedComment.getParent() != null
                        ? updatedComment.getParent().getId()
                        : null,
                updatedComment.getContent(),
                likes,
                updatedComment.isEdited(),
                updatedComment.isDeleted(),
                updatedComment.getCreatedAt(),
                updatedComment.getUpdatedAt()
        );
    }

    @Transactional
    public void deleteComment(UUID commentId, UUID userId) {

        // 1. Find comment
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Comment not found"));

        // 2. Verify ownership
        if (!comment.getUser().getId().equals(userId)) {
            throw new AccessDeniedException(
                    "You can only delete your own comments"
            );
        }

        // 3. Check whether already deleted
        if (comment.isDeleted()) {
            throw new IllegalStateException("Comment already deleted");
        }

        // 4. Soft delete
        comment.setDeleted(true);
        comment.setContent("This comment has been deleted.");

        // 5. Save
        commentRepository.save(comment);
    }

    @Transactional
    public void reportComment(
            UUID commentId,
            UUID userId,
            ReportCommentRequest request
    ) {
        // 1. Check comment
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Comment not found"));

        // 2. Check whether already reported
        if (commentReportRepository.existsByComment_IdAndUser_Id(
                commentId, userId)) {

            throw new IllegalStateException(
                    "You have already reported this comment"
            );
        }

        // 3. Find user
        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found"));

        // 4. Create report
        CommentReport report = new CommentReport();
        report.setComment(comment);
        report.setUser(user);
        report.setReason(request.reason());

        // 5. Save
        commentReportRepository.save(report);
    }
}