package org.gamehosting.platform.controller;

import org.gamehosting.platform.dto.game.HomeGameResponse;
import org.gamehosting.platform.service.HomeService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping
@RequiredArgsConstructor
public class HomeController {

    private final HomeService homeService;

    @GetMapping("/home")
    public ResponseEntity<Map<String, List<HomeGameResponse>>> getHomeData() {

        List<HomeGameResponse> featuredGames =
                homeService.getFeaturedGames();

        List<HomeGameResponse> trendingGames =
                homeService.getTrendingGames();

        return ResponseEntity.ok(
                Map.of(
                        "featuredGames", featuredGames,
                        "trendingGames", trendingGames
                )
        );
    }
}