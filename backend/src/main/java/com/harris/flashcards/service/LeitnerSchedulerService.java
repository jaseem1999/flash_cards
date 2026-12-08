package com.harris.flashcards.service;

import com.harris.flashcards.model.Rating;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

/**
 * Implements a 4-box Leitner spaced repetition schedule.
 *
 * <p>Box intervals:
 * <ul>
 *   <li>Box 1: 1 day</li>
 *   <li>Box 2: 3 days</li>
 *   <li>Box 3: 7 days</li>
 *   <li>Box 4: 14 days</li>
 * </ul>
 *
 * <p>Rating transitions:
 * <ul>
 *   <li>AGAIN: resets the card to Box 1 (next review in 1 day).</li>
 *   <li>GOOD: advances the card by 1 box (capped at Box 4).</li>
 *   <li>EASY: advances the card by 2 boxes (capped at Box 4).</li>
 * </ul>
 */
@Service
public class LeitnerSchedulerService {

    public static final int MIN_BOX = 1;
    public static final int MAX_BOX = 4;

    private static final Map<Integer, Integer> BOX_INTERVALS_DAYS = Map.of(
            1, 1,
            2, 3,
            3, 7,
            4, 14
    );

    public record ScheduleDecision(
            int previousBox,
            int newBox,
            int intervalDays,
            LocalDate nextReviewDate
    ) {}

    public ScheduleDecision schedule(int currentBox, Rating rating, LocalDate reviewDate) {
        validateBox(currentBox);
        if (rating == null) {
            throw new IllegalArgumentException("Rating must not be null");
        }
        if (reviewDate == null) {
            throw new IllegalArgumentException("Review date must not be null");
        }

        int newBox = switch (rating) {
            case AGAIN -> MIN_BOX;
            case GOOD -> Math.min(currentBox + 1, MAX_BOX);
            case EASY -> Math.min(currentBox + 2, MAX_BOX);
        };

        int intervalDays = intervalForBox(newBox);
        LocalDate nextReviewDate = reviewDate.plusDays(intervalDays);
        return new ScheduleDecision(currentBox, newBox, intervalDays, nextReviewDate);
    }

    public int intervalForBox(int boxNumber) {
        validateBox(boxNumber);
        return BOX_INTERVALS_DAYS.get(boxNumber);
    }

    public Map<Rating, Integer> previewIntervals(int currentBox) {
        validateBox(currentBox);
        Map<Rating, Integer> preview = new EnumMap<>(Rating.class);
        for (Rating rating : Rating.values()) {
            preview.put(rating, schedule(currentBox, rating, LocalDate.EPOCH).intervalDays());
        }
        return preview;
    }

    public boolean isDue(LocalDate nextReviewDate, LocalDate referenceDate) {
        if (nextReviewDate == null || referenceDate == null) {
            return false;
        }
        return !nextReviewDate.isAfter(referenceDate);
    }

    private void validateBox(int boxNumber) {
        if (boxNumber < MIN_BOX || boxNumber > MAX_BOX) {
            throw new IllegalArgumentException(
                    "Leitner box must be between " + MIN_BOX + " and " + MAX_BOX + ", got: " + boxNumber
            );
        }
    }
}
