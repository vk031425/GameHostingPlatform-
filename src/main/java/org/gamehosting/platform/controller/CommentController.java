package org.gamehosting.platform.controller;

import jakarta.validation.Valid;
import org.gamehosting.platform.dto.comment.*;
import org.gamehosting.platform.service.CommentService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;
import java.util.UUID;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    // GET comments for a game
    @GetMapping("/{gameId}")
    public ResponseEntity<List<CommentResponse>> getGameComments(
            @PathVariable UUID gameId
    ) {
        return ResponseEntity.ok(
                commentService.getGameComments(gameId)
        );
    }

    @PostMapping("/{gameId}")
    public ResponseEntity<CommentResponse> createComment(
            @PathVariable UUID gameId,
            @Valid @RequestBody CreateCommentRequest request,
            Authentication authentication
    ) {
        UUID userId = UUID.fromString(authentication.getName());

        CommentResponse response = commentService.createComment(
                gameId,
                userId,
                request
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{commentId}/like")
    public ResponseEntity<CommentLikeResponse> toggleLike(
            @PathVariable UUID commentId,
            Authentication authentication
    ) {
        UUID userId = UUID.fromString(authentication.getName());

        CommentLikeResponse response =
                commentService.toggleLike(commentId, userId);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/{commentId}")
    public ResponseEntity<CommentResponse> updateComment(
            @PathVariable UUID commentId,
            @Valid @RequestBody UpdateCommentRequest request,
            Authentication authentication
    ) {
        UUID userId = UUID.fromString(authentication.getName());

        CommentResponse response = commentService.updateComment(
                commentId,
                userId,
                request
        );

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<Map<String, String>> deleteComment(
            @PathVariable UUID commentId,
            Authentication authentication
    ) {
        UUID userId = UUID.fromString(authentication.getName());

        commentService.deleteComment(commentId, userId);

        return ResponseEntity.ok(
                Map.of("message", "Deleted")
        );
    }

    @PostMapping("/{commentId}/report")
    public ResponseEntity<Map<String, String>> reportComment(
            @PathVariable UUID commentId,
            @Valid @RequestBody ReportCommentRequest request,
            Authentication authentication
    ) {
        UUID userId = UUID.fromString(authentication.getName());

        commentService.reportComment(commentId, userId, request);

        return ResponseEntity.ok(
                Map.of("message", "Reported")
        );
    }
}