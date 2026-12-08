package com.harris.flashcards.controller;

import com.harris.flashcards.dto.StudyDtos.ReviewRequest;
import com.harris.flashcards.dto.StudyDtos.ReviewResponse;
import com.harris.flashcards.dto.StudyDtos.StudyCardDto;
import com.harris.flashcards.security.UserPrincipal;
import com.harris.flashcards.service.StudyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Tag(name = "Study", description = "Fetch due cards and submit Leitner box review ratings")
public class StudyController {

    private final StudyService studyService;

    public StudyController(StudyService studyService) {
        this.studyService = studyService;
    }

    @GetMapping("/decks/{deckId}/study/due")
    @Operation(summary = "Get cards currently due for review in a deck (paginated)")
    public ResponseEntity<Page<StudyCardDto>> getDueCards(
            @PathVariable Long deckId,
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 50) Pageable pageable
    ) {
        return ResponseEntity.ok(studyService.getDueCards(deckId, principal.getId(), pageable));
    }

    @PostMapping("/cards/{cardId}/review")
    @Operation(summary = "Submit a review rating (AGAIN, GOOD, EASY) for a card")
    public ResponseEntity<ReviewResponse> submitReview(
            @PathVariable Long cardId,
            @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(studyService.submitReview(cardId, principal.getId(), request));
    }
}
