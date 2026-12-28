
package org.gamehosting.platform.service;

import lombok.RequiredArgsConstructor;

import org.gamehosting.platform.dto.user.ProfileUpdateRequest;
import org.gamehosting.platform.entity.User;
import org.gamehosting.platform.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.gamehosting.platform.dto.user.PasswordUpdateRequest;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public User updateProfile(
            java.util.UUID userId,
            ProfileUpdateRequest request
    ) {

        User user = userRepository.findById(userId)
                .orElseThrow(AuthService.UserNotFoundException::new);

        user.setFullName(request.getFullName().trim());

        return user;
    }


    @Transactional
    public void updatePassword(
            UUID userId,
            PasswordUpdateRequest request
    ) {

        User user = userRepository.findById(userId)
                .orElseThrow(AuthService.UserNotFoundException::new);

        if (!passwordEncoder.matches(
                request.getCurrentPassword(),
                user.getPassword()
        )) {
            throw new IllegalArgumentException(
                    "Current password incorrect"
            );
        }

        user.setPassword(
                passwordEncoder.encode(request.getNewPassword())
        );
    }


    @Transactional
    public String updateProfilePicture(
            UUID userId,
            String fileKey
    ) {

        User user = userRepository.findById(userId)
                .orElseThrow(AuthService.UserNotFoundException::new);

        user.setProfilePicture(fileKey);

        return user.getProfilePicture();
    }


}
