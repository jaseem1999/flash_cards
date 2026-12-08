package com.harris.flashcards.service;

import com.harris.flashcards.dto.StatsDtos.BoxCount;
import com.harris.flashcards.dto.StatsDtos.DailyReviewStat;
import com.harris.flashcards.dto.StatsDtos.StatsResponse;
import com.harris.flashcards.exception.BadRequestException;
import com.harris.flashcards.repository.CardRepository;
import com.harris.flashcards.repository.ReviewLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class StatsService {

    private final CardRepository cardRepository;
    private final ReviewLogRepository reviewLogRepository;
    private final DeckService deckService;
    private final LeitnerSchedulerService schedulerService;
    private final Clock clock;

    public StatsService(CardRepository cardRepository,
                        ReviewLogRepository reviewLogRepository,
                        DeckService deckService,
                        LeitnerSchedulerService schedulerService,
                        Clock clock) {
        this.cardRepository = cardRepository;
        this.reviewLogRepository = reviewLogRepository;
        this.deckService = deckService;
        this.schedulerService = schedulerService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public StatsResponse getStats(Long userId, Long deckId, int days) {
        if (days < 1 || days > 90) {
            throw new BadRequestException("days must be between 1 and 90");
        }
        if (deckId != null) {
            deckService.getOwnedDeck(deckId, userId);
        }

        LocalDate today = LocalDate.now(clock);
        LocalDate startDate = today.minusDays(days - 1L);

        long totalCards = 0L;
        long dueTodayCards = 0L;
        List<Object[]> cardSummary = cardRepository.countTotalAndDue(userId, deckId, today);
        if (!cardSummary.isEmpty()) {
            Object[] row = cardSummary.get(0);
            totalCards = row[0] == null ? 0L : ((Number) row[0]).longValue();
            dueTodayCards = row[1] == null ? 0L : ((Number) row[1]).longValue();
        }

        Map<Integer, Long> boxMap = new HashMap<>();
        for (Object[] row : cardRepository.countCardsByBox(userId, deckId)) {
            int box = ((Number) row[0]).intValue();
            long count = ((Number) row[1]).longValue();
            boxMap.put(box, count);
        }
        List<BoxCount> cardsPerBox = new ArrayList<>();
        for (int box = LeitnerSchedulerService.MIN_BOX; box <= LeitnerSchedulerService.MAX_BOX; box++) {
            cardsPerBox.add(new BoxCount(
                    box,
                    schedulerService.intervalForBox(box),
                    boxMap.getOrDefault(box, 0L)
            ));
        }

        long totalReviews = 0L;
        long correctReviews = 0L;
        List<Object[]> reviewTotals = reviewLogRepository.countTotalAndCorrect(userId, deckId);
        if (!reviewTotals.isEmpty()) {
            Object[] row = reviewTotals.get(0);
            totalReviews = row[0] == null ? 0L : ((Number) row[0]).longValue();
            correctReviews = row[1] == null ? 0L : ((Number) row[1]).longValue();
        }

        double overallAccuracy = computeAccuracy(correctReviews, totalReviews);

        Map<LocalDate, DailyReviewStat> dailyMap = new HashMap<>();
        for (Object[] row : reviewLogRepository.findDailyStats(userId, deckId, startDate)) {
            LocalDate date = (LocalDate) row[0];
            long reviewed = ((Number) row[1]).longValue();
            long correct = ((Number) row[2]).longValue();
            dailyMap.put(date, new DailyReviewStat(date, reviewed, correct, computeAccuracy(correct, reviewed)));
        }

        List<DailyReviewStat> dailyReviews = new ArrayList<>(days);
        for (int i = 0; i < days; i++) {
            LocalDate date = startDate.plusDays(i);
            dailyReviews.add(dailyMap.getOrDefault(date, new DailyReviewStat(date, 0L, 0L, 0.0)));
        }

        int streak = calculateCurrentStreak(reviewLogRepository.findDistinctReviewedDatesDesc(userId), today);

        return new StatsResponse(
                deckId,
                totalCards,
                dueTodayCards,
                totalReviews,
                correctReviews,
                overallAccuracy,
                streak,
                cardsPerBox,
                dailyReviews
        );
    }

    int calculateCurrentStreak(List<LocalDate> distinctDatesDesc, LocalDate today) {
        if (distinctDatesDesc == null || distinctDatesDesc.isEmpty()) {
            return 0;
        }
        LocalDate expected = distinctDatesDesc.get(0).equals(today) ? today : today.minusDays(1);
        if (!distinctDatesDesc.get(0).equals(expected)) {
            return 0;
        }

        int streak = 0;
        for (LocalDate date : distinctDatesDesc) {
            if (date.equals(expected)) {
                streak++;
                expected = expected.minusDays(1);
            } else if (date.isBefore(expected)) {
                break;
            }
        }
        return streak;
    }

    private double computeAccuracy(long correct, long total) {
        if (total == 0) {
            return 0.0;
        }
        return Math.round((correct * 1000.0) / total) / 10.0;
    }
}
