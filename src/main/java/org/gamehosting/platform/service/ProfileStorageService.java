
package org.gamehosting.platform.service;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProfileStorageService {

    private final S3Presigner s3Presigner;
    private final S3Client s3Client;

    @Value("${app.r2.bucket}")
    private String bucket;

    private static final Map<String, String> ALLOWED_TYPES = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp"
    );

    public UploadUrlResult generateUploadUrl(
            UUID userId,
            String fileType
    ) {

        String extension = ALLOWED_TYPES.get(fileType);

        if (extension == null) {
            throw new IllegalArgumentException(
                    "Only JPEG, PNG and WebP images are allowed"
            );
        }

        String fileKey = "users/" + userId +
                "/profile-" + UUID.randomUUID() +
                "." + extension;

        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucket)
                .key(fileKey)
                .contentType(fileType)
                .build();

        PutObjectPresignRequest presignRequest =
                PutObjectPresignRequest.builder()
                        .signatureDuration(Duration.ofMinutes(5))
                        .putObjectRequest(putObjectRequest)
                        .build();

        String uploadUrl = s3Presigner
                .presignPutObject(presignRequest)
                .url()
                .toString();

        return new UploadUrlResult(uploadUrl, fileKey);
    }

    @Transactional
    public String confirmUpload(
            UUID userId,
            String fileKey
    ) {

        if (fileKey == null ||
                !fileKey.startsWith("users/" + userId + "/")) {

            throw new IllegalArgumentException(
                    "Invalid profile picture file key"
            );
        }

        HeadObjectResponse object;

        try {
            object = s3Client.headObject(
                    HeadObjectRequest.builder()
                            .bucket(bucket)
                            .key(fileKey)
                            .build()
            );
        }catch (software.amazon.awssdk.services.s3.model.S3Exception exception) {
                if (exception.statusCode() == 404) {
                    throw new IllegalArgumentException(
                            "Uploaded profile picture not found"
                    );
                }
                throw exception;
            }

        String contentType = object.contentType();

        if (contentType == null ||
                !ALLOWED_TYPES.containsKey(contentType)) {

            throw new IllegalArgumentException(
                    "Invalid profile picture type"
            );
        }

        // Additional size protection: 5 MB maximum.
        if (object.contentLength() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException(
                    "Profile picture cannot exceed 5 MB"
            );
        }

        return fileKey;
    }

    public record UploadUrlResult(
            String uploadUrl,
            String fileKey
    ) {}
}
