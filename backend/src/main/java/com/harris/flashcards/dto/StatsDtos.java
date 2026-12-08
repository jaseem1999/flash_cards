package com.harris.flashcards.dto;

import java.time.LocalDate;
import java.util.List;

public final class StatsDtos {

    private StatsDtos() {}

    public record DailyReviewStat(
            LocalDate date,
            long reviewedCount,
            long correctCount,
            double accuracyPercent
    ) {}

    public record BoxCount(
            int boxNumber,
            int intervalDays,
            long cardCount
    ) {}

    public record StatsResponse(
            Long deckId,
            long totalCards,
            long dueTodayCards,
            long totalReviews,
            long correctReviews,
            double overallAccuracyPercent,
            int currentStreakDays,
            List<BoxCount> cardsPerBox,
            List<DailyReviewStat> dailyReviews
    ) {}
}
