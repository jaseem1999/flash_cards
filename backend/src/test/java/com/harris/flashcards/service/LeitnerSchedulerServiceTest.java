package com.harris.flashcards.service;

import com.harris.flashcards.model.Rating;
import com.harris.flashcards.service.LeitnerSchedulerService.ScheduleDecision;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LeitnerSchedulerServiceTest {

    private LeitnerSchedulerService scheduler;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

    @BeforeEach
    void setUp() {
        scheduler = new LeitnerSchedulerService();
    }

    @ParameterizedTest
    @CsvSource({
            "1, AGAIN, 1, 1, 2026-12-09",
            "2, AGAIN, 1, 1, 2026-12-09",
            "3, AGAIN, 1, 1, 2026-12-09",
            "4, AGAIN, 1, 1, 2026-12-09",
            "1, GOOD,  2, 3, 2026-12-11",
            "2, GOOD,  3, 7, 2026-12-15",
            "3, GOOD,  4, 14, 2026-12-22",
            "4, GOOD,  4, 14, 2026-12-22",
            "1, EASY,  3, 7, 2026-12-15",
            "2, EASY,  4, 14, 2026-12-22",
            "3, EASY,  4, 14, 2026-12-22",
            "4, EASY,  4, 14, 2026-12-22"
    })
    void scheduleTransitionsAndCalculatesNextReviewDate(
            int currentBox,
            Rating rating,
            int expectedBox,
            int expectedIntervalDays,
            LocalDate expectedNextDate
    ) {
        ScheduleDecision decision = scheduler.schedule(currentBox, rating, TODAY);

        assertThat(decision.previousBox()).isEqualTo(currentBox);
        assertThat(decision.newBox()).isEqualTo(expectedBox);
        assertThat(decision.intervalDays()).isEqualTo(expectedIntervalDays);
        assertThat(decision.nextReviewDate()).isEqualTo(expectedNextDate);
    }

    @Test
    void isDueReturnsTrueForTodayAndPastAndFalseForFuture() {
        assertThat(scheduler.isDue(TODAY.minusDays(2), TODAY)).isTrue();
        assertThat(scheduler.isDue(TODAY, TODAY)).isTrue();
        assertThat(scheduler.isDue(TODAY.plusDays(1), TODAY)).isFalse();
        assertThat(scheduler.isDue(null, TODAY)).isFalse();
        assertThat(scheduler.isDue(TODAY, null)).isFalse();
    }

    @Test
    void previewIntervalsReflectsBoxTransitions() {
        Map<Rating, Integer> box1Preview = scheduler.previewIntervals(1);
        assertThat(box1Preview).containsEntry(Rating.AGAIN, 1)
                .containsEntry(Rating.GOOD, 3)
                .containsEntry(Rating.EASY, 7);

        Map<Rating, Integer> box3Preview = scheduler.previewIntervals(3);
        assertThat(box3Preview).containsEntry(Rating.AGAIN, 1)
                .containsEntry(Rating.GOOD, 14)
                .containsEntry(Rating.EASY, 14);
    }

    @Test
    void throwsOnInvalidBoxNumber() {
        assertThatThrownBy(() -> scheduler.schedule(0, Rating.GOOD, TODAY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("between 1 and 4");

        assertThatThrownBy(() -> scheduler.schedule(5, Rating.EASY, TODAY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("between 1 and 4");
    }

    @Test
    void throwsOnNullRatingOrNullReviewDate() {
        assertThatThrownBy(() -> scheduler.schedule(1, null, TODAY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Rating");

        assertThatThrownBy(() -> scheduler.schedule(1, Rating.GOOD, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Review date");
    }
}
