package com.harris.flashcards.service;

import com.harris.flashcards.exception.BadRequestException;
import com.harris.flashcards.repository.CardRepository;
import com.harris.flashcards.repository.ReviewLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class StatsServiceTest {

    @Mock
    private CardRepository cardRepository;
    @Mock
    private ReviewLogRepository reviewLogRepository;
    @Mock
    private DeckService deckService;

    private StatsService statsService;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC);
        statsService = new StatsService(
                cardRepository,
                reviewLogRepository,
                deckService,
                new LeitnerSchedulerService(),
                clock
        );
    }

    @Test
    void calculatesConsecutiveStudyStreakProperly() {
        List<LocalDate> dates = List.of(
                TODAY,
                TODAY.minusDays(1),
                TODAY.minusDays(2),
                TODAY.minusDays(4)
        );
        assertThat(statsService.calculateCurrentStreak(dates, TODAY)).isEqualTo(3);

        List<LocalDate> yesterdayOnly = List.of(TODAY.minusDays(1), TODAY.minusDays(2));
        assertThat(statsService.calculateCurrentStreak(yesterdayOnly, TODAY)).isEqualTo(2);

        List<LocalDate> staleDates = List.of(TODAY.minusDays(2));
        assertThat(statsService.calculateCurrentStreak(staleDates, TODAY)).isZero();
    }

    @Test
    void throwsBadRequestWhenDaysOutOfRange() {
        assertThatThrownBy(() -> statsService.getStats(1L, null, 0))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> statsService.getStats(1L, null, 100))
                .isInstanceOf(BadRequestException.class);
    }
}
