package org.gamehosting.platform.service;

import lombok.RequiredArgsConstructor;
import org.gamehosting.platform.dto.game.ConfirmWebUploadRequest;
import org.gamehosting.platform.dto.game.GameUploadUrlResponse;
import org.gamehosting.platform.dto.game.GetWebUploadUrlRequest;
import org.gamehosting.platform.entity.Game;
import org.gamehosting.platform.entity.GameScreenshot;
import org.gamehosting.platform.repository.GameRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GameBuildStorageService {

    private final GameRepository gameRepository;
    private final S3Presigner s3Presigner;
    private final S3Client s3Client;

    @Value("${app.r2.bucket}")
    private String bucket;

    @Transactional(readOnly = true)
    public GameUploadUrlResponse generateUploadUrl(
            UUID userId,
            UUID gameId,
            String version,
            String fileType
    ) {

        // Find game
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Game not found"
                        )
                );

        // Verify developer ownership
        if (!game.getDeveloper().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Not authorized"
            );
        }

        // Generate unique file key
        String uniqueId = UUID.randomUUID().toString();

        String fileKey = String.format(
                "games/%s/%s/%s-%s.zip",
                userId,
                gameId,
                version,
                uniqueId
        );

        // Build S3 PutObject request
        PutObjectRequest.Builder putObjectBuilder =
                PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(fileKey);

        // Include content type if supplied by frontend
        if (fileType != null && !fileType.isBlank()) {
            putObjectBuilder.contentType(fileType);
        }

        PutObjectRequest putObjectRequest =
                putObjectBuilder.build();

        // Generate presigned URL
        PutObjectPresignRequest presignRequest =
                PutObjectPresignRequest.builder()
                        .signatureDuration(Duration.ofMinutes(5))
                        .putObjectRequest(putObjectRequest)
                        .build();

        String uploadUrl = s3Presigner
                .presignPutObject(presignRequest)
                .url()
                .toString();

        return new GameUploadUrlResponse(
                uploadUrl,
                fileKey
        );
    }

    @Transactional
    public void confirmUpload(
            UUID userId,
            UUID gameId,
            String fileKey,
            String version
    ) {

        // Find game
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Game not found"
                        )
                );

        // Verify ownership
        if (!game.getDeveloper().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Not authorized"
            );
        }

        // Verify that the file key belongs to this user and game.
        String expectedPrefix =
                "games/" + userId + "/" + gameId + "/";

        if (!fileKey.startsWith(expectedPrefix)
                || !fileKey.endsWith(".zip")
                || fileKey.contains("..")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid file key"
            );
        }

        // Check whether uploaded object exists in R2.
        HeadObjectResponse fileInfo;

        try {

            HeadObjectRequest headRequest =
                    HeadObjectRequest.builder()
                            .bucket(bucket)
                            .key(fileKey)
                            .build();

            fileInfo = s3Client.headObject(headRequest);

        } catch (S3Exception exception) {

            if (exception.statusCode() == 404) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Upload not found"
                );
            }

            throw exception;
        }

        if (fileInfo.contentLength() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unable to verify uploaded file"
            );
        }

        // Remember previous build key.
        String previousFileKey = game.getBuildFileKey();

        // Update game build information.
        game.setBuildFileKey(fileKey);
        game.setBuildFileSize(fileInfo.contentLength());
        game.setBuildUploadedAt(java.time.LocalDateTime.now());

        game.setVersion(version);
        game.setStatus("pending");

        gameRepository.save(game);

        // Delete previous build if it is different.
        if (previousFileKey != null
                && !previousFileKey.isBlank()
                && !previousFileKey.equals(fileKey)) {

            try {

                DeleteObjectRequest deleteRequest =
                        DeleteObjectRequest.builder()
                                .bucket(bucket)
                                .key(previousFileKey)
                                .build();

                s3Client.deleteObject(deleteRequest);

            } catch (S3Exception exception) {

                // The new build is already saved.
                // Log this failure and clean up the old object separately.
                System.err.println(
                        "Failed to delete previous game build: "
                                + exception.getMessage()
                );
            }
        }
    }

    @Transactional(readOnly = true)
    public GameUploadUrlResponse generateMediaUploadUrl(
            UUID userId,
            UUID gameId,
            String fileType,
            String mediaType
    ) {

        // Validate media type
        if (!mediaType.equals("thumbnail")
                && !mediaType.equals("screenshot")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid media type"
            );
        }

        // Validate file type and determine extension
        String extension;

        switch (fileType.toLowerCase()) {
            case "image/jpeg" -> extension = "jpg";
            case "image/png" -> extension = "png";
            case "image/webp" -> extension = "webp";

            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported image file type"
            );
        }

        // Find game
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Game not found"
                        )
                );

        // Verify ownership
        if (!game.getDeveloper().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Not authorized"
            );
        }

        // Generate unique file key
        String uniqueId = UUID.randomUUID().toString();

        String fileKey = String.format(
                "games/%s/%s/media/%s-%s.%s",
                userId,
                gameId,
                mediaType,
                uniqueId,
                extension
        );

        // Create PutObject request
        PutObjectRequest putObjectRequest =
                PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(fileKey)
                        .contentType(fileType)
                        .build();

        // Generate presigned URL
        PutObjectPresignRequest presignRequest =
                PutObjectPresignRequest.builder()
                        .signatureDuration(Duration.ofMinutes(5))
                        .putObjectRequest(putObjectRequest)
                        .build();

        String uploadUrl = s3Presigner
                .presignPutObject(presignRequest)
                .url()
                .toString();

        return new GameUploadUrlResponse(
                uploadUrl,
                fileKey
        );
    }

    @Transactional
    public void confirmMediaUpload(
            UUID userId,
            UUID gameId,
            String fileKey,
            String mediaType
    ) {

        // Validate media type
        if (!"thumbnail".equals(mediaType)
                && !"screenshot".equals(mediaType)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid media type"
            );
        }

        // Find game
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Game not found"
                        )
                );

        // Verify ownership
        if (!game.getDeveloper().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Not authorized"
            );
        }

        // Verify object key belongs to this user, game and media type.
        String expectedPrefix =
                "games/" + userId + "/" + gameId + "/media/"
                        + mediaType + "-";

        if (!fileKey.startsWith(expectedPrefix)
                || fileKey.contains("..")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid file key"
            );
        }

        // Verify object exists in R2
        HeadObjectResponse fileInfo;

        try {

            HeadObjectRequest headRequest =
                    HeadObjectRequest.builder()
                            .bucket(bucket)
                            .key(fileKey)
                            .build();

            fileInfo = s3Client.headObject(headRequest);

        } catch (S3Exception exception) {

            if (exception.statusCode() == 404) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Upload not found"
                );
            }

            throw exception;
        }

        // Validate content type metadata
        String contentType = fileInfo.contentType();

        if (contentType == null ||
                !(contentType.equalsIgnoreCase("image/jpeg")
                        || contentType.equalsIgnoreCase("image/png")
                        || contentType.equalsIgnoreCase("image/webp"))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported image file type"
            );
        }

        // Validate file size is not empty
        if (fileInfo.contentLength() == null
                || fileInfo.contentLength() <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid uploaded file"
            );
        }

        // Save media reference
        if ("thumbnail".equals(mediaType)) {

            game.setThumbnailUrl(fileKey);

        } else {

            GameScreenshot screenshot = new GameScreenshot();

            screenshot.setGame(game);
            screenshot.setImageUrl(fileKey);

            int nextDisplayOrder = game.getScreenshots()
                    .stream()
                    .mapToInt(GameScreenshot::getDisplayOrder)
                    .max()
                    .orElse(-1) + 1;

            screenshot.setDisplayOrder(nextDisplayOrder);

            game.getScreenshots().add(screenshot);
        }

        gameRepository.save(game);
    }

    public GameUploadUrlResponse generateWebUploadUrl(
            UUID userId,
            GetWebUploadUrlRequest request
    ) {
        Game game = gameRepository.findById(request.gameId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Game not found"
                        )
                );

        // Verify game ownership
        if (!game.getDeveloper().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to upload files for this game"
            );
        }

        String filePath = request.filePath();

        // Validate relative file path
        if (filePath.startsWith("/")
                || filePath.startsWith("\\")
                || filePath.contains("\\")
                || filePath.contains("..")
                || filePath.contains("?")
                || filePath.contains("#")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid file path"
            );
        }

        // Reject empty path segments and current-directory segments
        for (String segment : filePath.split("/", -1)) {
            if (segment.isBlank() || segment.equals(".")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid file path"
                );
            }
        }

        String fileKey = "games/" + userId
                + "/" + game.getId()
                + "/web/"
                + filePath;

        String contentType = request.fileType() == null
                || request.fileType().isBlank()
                ? "application/octet-stream"
                : request.fileType();

        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucket)
                .key(fileKey)
                .contentType(contentType)
                .build();

        PutObjectPresignRequest presignRequest =
                PutObjectPresignRequest.builder()
                        .signatureDuration(Duration.ofMinutes(5))
                        .putObjectRequest(putObjectRequest)
                        .build();

        PresignedPutObjectRequest presignedRequest =
                s3Presigner.presignPutObject(presignRequest);

        return new GameUploadUrlResponse(
                presignedRequest.url().toString(),
                fileKey
        );
    }

    @Transactional
    public void confirmWebUpload(UUID userId, ConfirmWebUploadRequest request) {

        Game game = gameRepository.findById(request.gameId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Game not found"
                        )
                );

        // Verify ownership
        if (!game.getDeveloper().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to update this game"
            );
        }

        // Expected index.html location
        String indexFileKey = "games/" + userId
                + "/" + game.getId()
                + "/web/index.html";

        // Verify that index.html exists in R2
        try {
            HeadObjectRequest headRequest = HeadObjectRequest.builder()
                    .bucket(bucket)
                    .key(indexFileKey)
                    .build();

            s3Client.headObject(headRequest);

        } catch (NoSuchKeyException e) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "index.html not found in uploaded folder"
            );

        } catch (S3Exception e) {

            if (e.statusCode() == 404) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "index.html not found in uploaded folder"
                );
            }

            throw e;
        }

        // Update game entry point
        game.setWebEntry(indexFileKey);

        gameRepository.save(game);
    }

    @Transactional
    public void deleteGame(UUID userId, UUID gameId) {

        Game game = gameRepository.findById(gameId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Game not found"
                        )
                );

        // Verify ownership
        if (!game.getDeveloper().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to delete this game"
            );
        }

        // Collect all known file keys. A Set avoids deleting duplicates.
        Set<String> fileKeys = new HashSet<>();

        if (game.getBuildFileKey() != null
                && !game.getBuildFileKey().isBlank()) {
            fileKeys.add(game.getBuildFileKey());
        }

        if (game.getThumbnailUrl() != null
                && !game.getThumbnailUrl().isBlank()) {
            fileKeys.add(game.getThumbnailUrl());
        }

        if (game.getScreenshots() != null) {
            game.getScreenshots().stream()
                    .map(GameScreenshot::getImageUrl)
                    .filter(Objects::nonNull)
                    .filter(key -> !key.isBlank())
                    .forEach(fileKeys::add);
        }

        // Collect every object inside the game's web folder.
        String webPrefix = "games/" + userId
                + "/" + gameId + "/web/";

        ListObjectsV2Request listRequest =
                ListObjectsV2Request.builder()
                        .bucket(bucket)
                        .prefix(webPrefix)
                        .build();

        for (ListObjectsV2Response page :
                s3Client.listObjectsV2Paginator(listRequest)) {

            page.contents().stream()
                    .map(S3Object::key)
                    .filter(Objects::nonNull)
                    .forEach(fileKeys::add);
        }

        // Delete all collected objects from R2.
        for (String fileKey : fileKeys) {

            s3Client.deleteObject(
                    DeleteObjectRequest.builder()
                            .bucket(bucket)
                            .key(fileKey)
                            .build()
            );
        }

        // Finally delete the game from PostgreSQL.
        gameRepository.delete(game);
    }
}