package com.harris.flashcards.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class CardDtos {

    private CardDtos() {}

    public record CardRequest(
            @NotBlank(message = "Front text is required")
            @Size(max = 2000, message = "Front text must be at most 2000 characters")
            String frontText,

            @NotBlank(message = "Back text is required")
            @Size(max = 2000, message = "Back text must be at most 2000 characters")
            String backText,

            @Size(max = 255, message = "Tags must be at most 255 characters")
            String tags
    ) {}

    public record CardResponse(
            Long id,
            Long deckId,
            String frontText,
            String backText,
            String tags,
            int boxNumber,
            LocalDate nextReviewDate,
            boolean dueToday,
            LocalDateTime lastReviewedAt,
            int reviewCount,
            int lapseCount,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    public record CsvImportError(
            long lineNumber,
            String message
    ) {}

    public record CsvImportResponse(
            Long deckId,
            int importedCount,
            int skippedCount,
            List<CsvImportError> errors
    ) {}
}
