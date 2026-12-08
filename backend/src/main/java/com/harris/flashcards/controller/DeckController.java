package com.harris.flashcards.controller;

import com.harris.flashcards.dto.DeckDtos.DeckRequest;
import com.harris.flashcards.dto.DeckDtos.DeckResponse;
import com.harris.flashcards.security.UserPrincipal;
import com.harris.flashcards.service.DeckService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/decks")
@Tag(name = "Decks", description = "Manage flashcard decks with due today and total counts")
public class DeckController {

    private final DeckService deckService;

    public DeckController(DeckService deckService) {
        this.deckService = deckService;
    }

    @GetMapping
    @Operation(summary = "List the authenticated user's decks (paginated)")
    public ResponseEntity<Page<DeckResponse>> listDecks(
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 20, sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(deckService.listDecks(principal.getId(), pageable));
    }

    @GetMapping("/{deckId}")
    @Operation(summary = "Get a single deck by ID")
    public ResponseEntity<DeckResponse> getDeck(
            @PathVariable Long deckId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(deckService.getDeck(deckId, principal.getId()));
    }

    @PostMapping
    @Operation(summary = "Create a new deck")
    public ResponseEntity<DeckResponse> createDeck(
            @Valid @RequestBody DeckRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(deckService.createDeck(principal.getId(), request));
    }

    @PutMapping("/{deckId}")
    @Operation(summary = "Update an existing deck")
    public ResponseEntity<DeckResponse> updateDeck(
            @PathVariable Long deckId,
            @Valid @RequestBody DeckRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(deckService.updateDeck(deckId, principal.getId(), request));
    }

    @DeleteMapping("/{deckId}")
    @Operation(summary = "Delete a deck and all of its cards")
    public ResponseEntity<Void> deleteDeck(
            @PathVariable Long deckId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        deckService.deleteDeck(deckId, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
