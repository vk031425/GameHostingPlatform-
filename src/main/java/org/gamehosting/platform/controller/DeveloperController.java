package org.gamehosting.platform.controller;

import org.gamehosting.platform.dto.game.*;
import org.gamehosting.platform.service.GameService;
import org.gamehosting.platform.service.GameBuildStorageService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/developer")
@RequiredArgsConstructor
public class DeveloperController {

    private final GameService gameService;
    private final GameBuildStorageService gameBuildStorageService;

    // GET Developer Overview
    @GetMapping("/overview")
    public ResponseEntity<DeveloperOverviewResponse> getOverview(
            Authentication authentication
    ) {
        UUID developerId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                gameService.getDeveloperOverview(developerId)
        );
    }

    // GET Developer's Games
    @GetMapping("/mygames")
    public ResponseEntity<?> getMyGames(
            Authentication authentication
    ) {
        UUID developerId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                gameService.getDeveloperGames(developerId)
        );
    }

    // DELETE Developer's Game
    @DeleteMapping("/game/{id}")
    public ResponseEntity<Map<String, String>> deleteGame(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        System.out.println("Delete request reached");
        UUID developerId = UUID.fromString(authentication.getName());

        gameBuildStorageService.deleteGame(developerId, id);

        return ResponseEntity.ok(
                Map.of("message", "Game deleted successfully")
        );
    }

    // GET Game Details for Editing
    @GetMapping("/game/{id}")
    public ResponseEntity<DeveloperGameDetailResponse> getGame(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        UUID developerId = UUID.fromString(authentication.getName());

        return ResponseEntity.ok(
                gameService.getDeveloperGame(developerId, id)
        );
    }

    // UPDATE Game
    @PutMapping("/game/{id}")
    public ResponseEntity<Map<String, String>> updateGame(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateDeveloperGameRequest request,
            Authentication authentication
    ) {
        UUID developerId = UUID.fromString(authentication.getName());

        gameService.updateDeveloperGame(developerId, id, request);

        return ResponseEntity.ok(
                Map.of("message", "Game updated successfully")
        );
    }
}