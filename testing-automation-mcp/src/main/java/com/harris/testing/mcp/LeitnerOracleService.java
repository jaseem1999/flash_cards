package com.harris.testing.mcp;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Deterministic verification oracle for LeitnerCards 4-box spaced repetition rules.
 */
public final class LeitnerOracleService {

    public static final int MIN_BOX = 1;
    public static final int MAX_BOX = 4;

    private static final Map<Integer, Integer> BOX_INTERVALS = Map.of(
            1, 1,
            2, 3,
            3, 7,
            4, 14
    );

    public enum Rating {
        AGAIN, GOOD, EASY
    }

    public Map<String, Object> evaluate(int currentBox, String ratingName, String reviewDateIso) {
        if (currentBox < MIN_BOX || currentBox > MAX_BOX) {
            throw new IllegalArgumentException("currentBox must be between 1 and 4, got: " + currentBox);
        }
        Rating rating = Rating.valueOf(ratingName.trim().toUpperCase());
        LocalDate reviewDate = (reviewDateIso == null || reviewDateIso.isBlank())
                ? LocalDate.now()
                : LocalDate.parse(reviewDateIso.trim());

        int newBox = switch (rating) {
            case AGAIN -> MIN_BOX;
            case GOOD -> Math.min(currentBox + 1, MAX_BOX);
            case EASY -> Math.min(currentBox + 2, MAX_BOX);
        };
        int intervalDays = BOX_INTERVALS.get(newBox);
        LocalDate nextReviewDate = reviewDate.plusDays(intervalDays);

        Map<String, Integer> previews = new LinkedHashMap<>();
        Map<Rating, Integer> enumPreviews = new EnumMap<>(Rating.class);
        for (Rating r : Rating.values()) {
            int previewBox = switch (r) {
                case AGAIN -> MIN_BOX;
                case GOOD -> Math.min(currentBox + 1, MAX_BOX);
                case EASY -> Math.min(currentBox + 2, MAX_BOX);
            };
            int days = BOX_INTERVALS.get(previewBox);
            enumPreviews.put(r, days);
            previews.put(r.name(), days);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("previousBox", currentBox);
        result.put("rating", rating.name());
        result.put("newBox", newBox);
        result.put("intervalDays", intervalDays);
        result.put("reviewDate", reviewDate.toString());
        result.put("nextReviewDate", nextReviewDate.toString());
        result.put("intervalPreviewByRating", previews);
        return result;
    }
}
