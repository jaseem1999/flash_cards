package com.harris.flashcards.dto;

import com.harris.flashcards.model.Rating;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.Map;

public final class StudyDtos {

    private StudyDtos() {}

    public record ReviewRequest(
            @NotNull(message = "Rating is required (AGAIN, GOOD, or EASY)")
            Rating rating
    ) {}

    public record ReviewResponse(
            Long cardId,
            Long deckId,
            Rating rating,
            int previousBox,
            int newBox,
            int intervalDays,
            LocalDate nextReviewDate,
            long remainingDueToday
    ) {}

    public record StudyCardDto(
            Long id,
            Long deckId,
            String frontText,
            String backText,
            String tags,
            int boxNumber,
            LocalDate nextReviewDate,
            int reviewCount,
            int lapseCount,
            Map<Rating, Integer> nextIntervalDaysByRating
    ) {}
}
