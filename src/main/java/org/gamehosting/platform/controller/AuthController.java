
package org.gamehosting.platform.controller;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.gamehosting.platform.dto.auth.AuthUserResponse;
import org.gamehosting.platform.dto.auth.SigninRequest;
import org.gamehosting.platform.dto.auth.SignupRequest;
import org.gamehosting.platform.service.AuthService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Value("${app.jwt.expiration}")
    private long jwtExpiration;

    @PostMapping("/signup")
    public ResponseEntity<?> signup(
            @Valid @RequestBody SignupRequest request
    ) {
        authService.signup(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(Map.of(
                        "message", "Account created successfully"
                ));
    }

    @PostMapping("/signin")
    public ResponseEntity<?> signin(
            @Valid @RequestBody SigninRequest request,
            HttpServletResponse response
    ) {
        AuthService.AuthResult result = authService.signin(request);

        ResponseCookie cookie = ResponseCookie
                .from("token", result.token())
                .httpOnly(true)
                .secure(true)
                .sameSite("None")
                .path("/")
                .maxAge(Duration.ofMillis(jwtExpiration))
                .build();

        response.addHeader(
                "Set-Cookie",
                cookie.toString()
        );

        return ResponseEntity.ok(
                Map.of(
                        "message", "Login successful",
                        "user", result.user()
                )
        );
    }


    @GetMapping("/verify")
    public ResponseEntity<?> verify(
            @org.springframework.security.core.annotation.AuthenticationPrincipal
            String userId
    ) {

        AuthUserResponse user = authService.getAuthenticatedUser(
                java.util.UUID.fromString(userId)
        );

        return ResponseEntity.ok(
                Map.of("user", user)
        );
    }


    @PostMapping("/logout")
    public ResponseEntity<?> logout(
            HttpServletResponse response
    ) {

        ResponseCookie cookie = ResponseCookie
                .from("token", "")
                .httpOnly(true)
                .secure(true)
                .sameSite("None")
                .path("/")
                .maxAge(Duration.ZERO)
                .build();

        response.addHeader(
                "Set-Cookie",
                cookie.toString()
        );

        return ResponseEntity.ok(
                Map.of("message", "Logged out successfully")
        );
    }


}
