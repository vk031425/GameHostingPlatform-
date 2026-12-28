package org.gamehosting.platform.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.gamehosting.platform.dto.game.*;
import org.gamehosting.platform.service.GameBuildStorageService;
import org.gamehosting.platform.service.GameService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/game-upload")
@RequiredArgsConstructor
public class GameUploadController {

    private final GameService gameService;
    private final GameBuildStorageService gameBuildStorageService;

    // POST /game-upload/create
    @PostMapping("/create")
    public ResponseEntity<?> createGame(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody CreateGameRequest request
    ) {

        UUID gameId = gameService.createGame(
                UUID.fromString(userId),
                request
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(Map.of(
                        "message", "Game created successfully",
                        "gameId", gameId
                ));
    }

    // POST /game-upload/get-upload-url
    @PostMapping("/get-upload-url")
    public ResponseEntity<GameUploadUrlResponse> getUploadUrl(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody GetGameUploadUrlRequest request
    ) {

        GameUploadUrlResponse response =
                gameBuildStorageService.generateUploadUrl(
                        UUID.fromString(userId),
                        request.getGameId(),
                        request.getVersion(),
                        request.getFileType()
                );

        return ResponseEntity.ok(response);
    }

    // POST /game-upload/confirm-upload
    @PostMapping("/confirm-upload")
    public ResponseEntity<?> confirmUpload(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody ConfirmGameUploadRequest request
    ) {

        gameBuildStorageService.confirmUpload(
                UUID.fromString(userId),
                request.getGameId(),
                request.getFileKey(),
                request.getVersion()
        );

        return ResponseEntity.ok(
                Map.of("message", "Build updated successfully")
        );
    }

    // POST /game-upload/get-media-upload-url
    @PostMapping("/get-media-upload-url")
    public ResponseEntity<GameUploadUrlResponse> getMediaUploadUrl(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody GetMediaUploadUrlRequest request
    ) {

        GameUploadUrlResponse response =
                gameBuildStorageService.generateMediaUploadUrl(
                        UUID.fromString(userId),
                        request.getGameId(),
                        request.getFileType(),
                        request.getMediaType()
                );

        return ResponseEntity.ok(response);
    }

    // POST /game-upload/confirm-media-upload
    @PostMapping("/confirm-media-upload")
    public ResponseEntity<?> confirmMediaUpload(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody ConfirmMediaUploadRequest request
    ) {

        gameBuildStorageService.confirmMediaUpload(
                UUID.fromString(userId),
                request.getGameId(),
                request.getFileKey(),
                request.getMediaType()
        );

        return ResponseEntity.ok(
                Map.of("message", "Media uploaded successfully")
        );
    }

    @PostMapping("/get-web-upload-url")
    public ResponseEntity<GameUploadUrlResponse> getWebUploadUrl(
            @Valid @RequestBody GetWebUploadUrlRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        UUID userId = UUID.fromString(userDetails.getUsername());

        GameUploadUrlResponse response =
                gameBuildStorageService.generateWebUploadUrl(
                        userId,
                        request
                );

        return ResponseEntity.ok(response);
    }

    @PostMapping("/confirm-web-upload")
    public ResponseEntity<Map<String, String>> confirmWebUpload(
            @Valid @RequestBody ConfirmWebUploadRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        UUID userId = UUID.fromString(userDetails.getUsername());

        gameBuildStorageService.confirmWebUpload(userId, request);

        return ResponseEntity.ok(
                Map.of("message", "Web upload confirmed successfully")
        );
    }

    @DeleteMapping("/delete/{gameId}")
    public ResponseEntity<Map<String, String>> deleteGame(
            @PathVariable UUID gameId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        UUID userId = UUID.fromString(userDetails.getUsername());

        gameBuildStorageService.deleteGame(userId, gameId);

        return ResponseEntity.ok(
                Map.of("message", "Game deleted successfully")
        );
    }
}