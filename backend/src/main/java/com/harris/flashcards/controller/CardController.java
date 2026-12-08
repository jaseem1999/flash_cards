package com.harris.flashcards.controller;

import com.harris.flashcards.dto.CardDtos.CardRequest;
import com.harris.flashcards.dto.CardDtos.CardResponse;
import com.harris.flashcards.dto.CardDtos.CsvImportResponse;
import com.harris.flashcards.security.UserPrincipal;
import com.harris.flashcards.service.CardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/decks/{deckId}/cards")
@Tag(name = "Cards", description = "Create, search, edit, delete, and CSV-import flashcards")
public class CardController {

    private final CardService cardService;

    public CardController(CardService cardService) {
        this.cardService = cardService;
    }

    @GetMapping
    @Operation(summary = "List and search cards in a deck (paginated)")
    public ResponseEntity<Page<CardResponse>> listCards(
            @PathVariable Long deckId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer boxNumber,
            @RequestParam(defaultValue = "false") boolean dueOnly,
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(
                cardService.listCards(deckId, principal.getId(), search, boxNumber, dueOnly, pageable)
        );
    }

    @GetMapping("/{cardId}")
    @Operation(summary = "Get a single card in a deck")
    public ResponseEntity<CardResponse> getCard(
            @PathVariable Long deckId,
            @PathVariable Long cardId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(cardService.getCard(deckId, cardId, principal.getId()));
    }

    @PostMapping
    @Operation(summary = "Create a new card in a deck (starts in Box 1, due today)")
    public ResponseEntity<CardResponse> createCard(
            @PathVariable Long deckId,
            @Valid @RequestBody CardRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cardService.createCard(deckId, principal.getId(), request));
    }

    @PutMapping("/{cardId}")
    @Operation(summary = "Update a card's front/back text or tags")
    public ResponseEntity<CardResponse> updateCard(
            @PathVariable Long deckId,
            @PathVariable Long cardId,
            @Valid @RequestBody CardRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(cardService.updateCard(deckId, cardId, principal.getId(), request));
    }

    @DeleteMapping("/{cardId}")
    @Operation(summary = "Delete a card")
    public ResponseEntity<Void> deleteCard(
            @PathVariable Long deckId,
            @PathVariable Long cardId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        cardService.deleteCard(deckId, cardId, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Import cards into a deck from a CSV file (front,back[,tags])")
    public ResponseEntity<CsvImportResponse> importCsv(
            @PathVariable Long deckId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(cardService.importCsv(deckId, principal.getId(), file));
    }
}
