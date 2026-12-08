package com.harris.flashcards.dto;

public record AdminOverviewResponse(
        long totalUsers,
        long totalDecks,
        long totalCards,
        long totalReviews
) {}
