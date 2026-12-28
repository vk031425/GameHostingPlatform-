
package org.gamehosting.platform.controller;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.gamehosting.platform.dto.user.*;
import org.gamehosting.platform.entity.User;
import org.gamehosting.platform.service.AccountDeletionService;
import org.gamehosting.platform.service.ProfileStorageService;
import org.gamehosting.platform.service.UserService;

import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final ProfileStorageService profileStorageService;
    private final AccountDeletionService accountDeletionService;

    @PutMapping("/profile/update")
    public ResponseEntity<?> updateProfile(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody ProfileUpdateRequest request
    ) {

        User user = userService.updateProfile(
                UUID.fromString(userId),
                request
        );

        return ResponseEntity.ok(
                Map.of(
                        "message", "Profile updated successfully",
                        "user", new ProfileUpdateResponse(
                                user.getFullName(),
                                user.getProfilePicture()
                        )
                )
        );
    }


    @PutMapping("/password/update")
    public ResponseEntity<?> updatePassword(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody PasswordUpdateRequest request
    ) {

        userService.updatePassword(
                UUID.fromString(userId),
                request
        );

        return ResponseEntity.ok(
                Map.of("message", "Password updated successfully")
        );
    }


    @PostMapping("/profile-pic/get-upload-url")
    public ResponseEntity<?> getProfileUploadUrl(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody ProfileUploadRequest request
    ) {

        ProfileStorageService.UploadUrlResult result =
                profileStorageService.generateUploadUrl(
                        UUID.fromString(userId),
                        request.getFileType()
                );

        return ResponseEntity.ok(
                Map.of(
                        "uploadUrl", result.uploadUrl(),
                        "fileKey", result.fileKey()
                )
        );
    }

    @PostMapping("/profile-pic/confirm-upload")
    public ResponseEntity<?> confirmProfileUpload(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody ProfileUploadConfirmRequest request
    ) {

        UUID authenticatedUserId = UUID.fromString(userId);

        String fileKey = profileStorageService.confirmUpload(
                authenticatedUserId,
                request.getFileKey()
        );

        String profilePicture = userService.updateProfilePicture(
                authenticatedUserId,
                fileKey
        );

        return ResponseEntity.ok(
                Map.of(
                        "message", "Profile picture updated successfully",
                        "profilepic", profilePicture
                )
        );
    }


    @DeleteMapping("/delete-account")
    public ResponseEntity<?> deleteAccount(
            @AuthenticationPrincipal String userId,
            @Valid @RequestBody DeleteAccountRequest request,
            HttpServletResponse response
    ) {

        accountDeletionService.deleteAccount(
                UUID.fromString(userId),
                request
        );

        // Clear the authentication cookie.
        ResponseCookie cookie = ResponseCookie
                .from("token", "")
                .httpOnly(true)
                .secure(true)
                .sameSite("None")
                .path("/")
                .maxAge(Duration.ZERO)
                .build();

        response.addHeader("Set-Cookie", cookie.toString());

        return ResponseEntity.ok(
                Map.of("message", "Account deleted successfully")
        );
    }

}
