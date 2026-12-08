package com.harris.flashcards.controller;

import com.harris.flashcards.dto.StatsDtos.StatsResponse;
import com.harris.flashcards.security.UserPrincipal;
import com.harris.flashcards.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stats")
@Tag(name = "Statistics", description = "Daily review counts, accuracy, study streak, and Leitner box distribution")
public class StatsController {

    private final StatsService statsService;

    public StatsController(StatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping
    @Operation(summary = "Get learning stats overall or filtered by deckId")
    public ResponseEntity<StatsResponse> getStats(
            @RequestParam(required = false) Long deckId,
            @RequestParam(defaultValue = "14") int days,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(statsService.getStats(principal.getId(), deckId, days));
    }
}
