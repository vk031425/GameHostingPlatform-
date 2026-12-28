
package org.gamehosting.platform.service;

import lombok.RequiredArgsConstructor;
import org.gamehosting.platform.dto.auth.AuthUserResponse;
import org.gamehosting.platform.dto.auth.SigninRequest;
import org.gamehosting.platform.dto.auth.SignupRequest;
import org.gamehosting.platform.entity.User;
import org.gamehosting.platform.repository.UserRepository;
import org.gamehosting.platform.security.JwtService;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public void signup(SignupRequest request) {

        String username = request.getUsername()
                .trim()
                .toLowerCase(Locale.ROOT);

        String email = request.getEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already registered");
        }

        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Username already taken");
        }

        User user = new User();

        user.setFullName(request.getFullName().trim());
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            // Handles concurrent signup attempts that pass the initial checks.
            throw new IllegalArgumentException(
                    "Email or username is already registered"
            );
        }
    }

    @Transactional(readOnly = true)
    public AuthResult signin(SigninRequest request) {

        String identifier = request.getIdentifier()
                .trim()
                .toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmail(identifier)
                .or(() -> userRepository.findByUsername(identifier))
                .orElseThrow(() ->
                        new IllegalArgumentException("Invalid credentials")
                );

        if (user.isBlocked()) {
            throw new AccountBlockedException();
        }

        if (!passwordEncoder.matches(
                request.getPassword(),
                user.getPassword()
        )) {
            throw new IllegalArgumentException("Invalid credentials");
        }

        String token = jwtService.generateToken(user.getId());

        AuthUserResponse userResponse = new AuthUserResponse(
                user.getId(),
                user.getFullName(),
                user.getUsername(),
                user.getEmail(),
                user.getProfilePicture(),
                user.getGamesPlayed(),
                user.getReviewsPosted(),
                user.getCreatedAt()
        );

        return new AuthResult(token, userResponse);
    }


    @Transactional(readOnly = true)
    public AuthUserResponse getAuthenticatedUser(UUID userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new UserNotFoundException()
                );

        return new AuthUserResponse(
                user.getId(),
                user.getFullName(),
                user.getUsername(),
                user.getEmail(),
                user.getProfilePicture(),
                user.getGamesPlayed(),
                user.getReviewsPosted(),
                user.getCreatedAt()
        );
    }

    public static class UserNotFoundException
            extends RuntimeException {}


    public record AuthResult(
            String token,
            AuthUserResponse user
    ) {}

    public static class AccountBlockedException
            extends RuntimeException {}
}
