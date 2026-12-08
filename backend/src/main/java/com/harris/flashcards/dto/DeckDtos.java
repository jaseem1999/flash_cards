package com.harris.flashcards.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class DeckDtos {

    private DeckDtos() {}

    public record DeckRequest(
            @NotBlank(message = "Deck name is required")
            @Size(max = 120, message = "Deck name must be at most 120 characters")
            String name,

            @Size(max = 500, message = "Description must be at most 500 characters")
            String description
    ) {}

    public record DeckResponse(
            Long id,
            String name,
            String description,
            long totalCards,
            long dueTodayCards,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}
}
