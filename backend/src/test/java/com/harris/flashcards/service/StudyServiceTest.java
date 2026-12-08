package com.harris.flashcards.service;

import com.harris.flashcards.dto.StudyDtos.ReviewRequest;
import com.harris.flashcards.dto.StudyDtos.ReviewResponse;
import com.harris.flashcards.exception.ForbiddenException;
import com.harris.flashcards.exception.ResourceNotFoundException;
import com.harris.flashcards.model.Card;
import com.harris.flashcards.model.Deck;
import com.harris.flashcards.model.Rating;
import com.harris.flashcards.model.ReviewLog;
import com.harris.flashcards.model.User;
import com.harris.flashcards.repository.CardRepository;
import com.harris.flashcards.repository.ReviewLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudyServiceTest {

    @Mock
    private CardRepository cardRepository;

    @Mock
    private ReviewLogRepository reviewLogRepository;

    @Mock
    private DeckService deckService;

    private StudyService studyService;
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        studyService = new StudyService(
                cardRepository,
                reviewLogRepository,
                deckService,
                new LeitnerSchedulerService(),
                FIXED_CLOCK
        );
    }

    @Test
    void submitGoodAdvancesBoxSchedulesFutureDueDateAndLogsReview() {
        Card card = sampleCard(10L, 1L, 100L, 2);
        when(cardRepository.findById(100L)).thenReturn(Optional.of(card));
        when(cardRepository.countByDeckIdAndNextReviewDateLessThanEqual(10L, LocalDate.of(2026, 12, 8)))
                .thenReturn(4L);

        ReviewResponse response = studyService.submitReview(100L, 1L, new ReviewRequest(Rating.GOOD));

        assertThat(response.previousBox()).isEqualTo(2);
        assertThat(response.newBox()).isEqualTo(3);
        assertThat(response.intervalDays()).isEqualTo(7);
        assertThat(response.nextReviewDate()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(response.remainingDueToday()).isEqualTo(4L);

        assertThat(card.getBoxNumber()).isEqualTo(3);
        assertThat(card.getReviewCount()).isEqualTo(1);
        assertThat(card.getLapseCount()).isEqualTo(0);

        ArgumentCaptor<ReviewLog> logCaptor = ArgumentCaptor.forClass(ReviewLog.class);
        verify(reviewLogRepository).save(logCaptor.capture());
        assertThat(logCaptor.getValue().getRating()).isEqualTo(Rating.GOOD);
        assertThat(logCaptor.getValue().getReviewedDate()).isEqualTo(LocalDate.of(2026, 12, 8));
    }

    @Test
    void submitAgainResetsCardToBoxOneAndIncrementsLapseCount() {
        Card card = sampleCard(10L, 1L, 100L, 4);
        when(cardRepository.findById(100L)).thenReturn(Optional.of(card));
        when(cardRepository.countByDeckIdAndNextReviewDateLessThanEqual(any(), any())).thenReturn(1L);

        ReviewResponse response = studyService.submitReview(100L, 1L, new ReviewRequest(Rating.AGAIN));

        assertThat(response.previousBox()).isEqualTo(4);
        assertThat(response.newBox()).isEqualTo(1);
        assertThat(response.intervalDays()).isEqualTo(1);
        assertThat(response.nextReviewDate()).isEqualTo(LocalDate.of(2026, 12, 9));
        assertThat(card.getBoxNumber()).isEqualTo(1);
        assertThat(card.getLapseCount()).isEqualTo(1);
        assertThat(card.getReviewCount()).isEqualTo(1);
    }

    @Test
    void submitReviewThrowsForbiddenForAnotherUsersCard() {
        Card card = sampleCard(10L, 1L, 100L, 1);
        when(cardRepository.findById(100L)).thenReturn(Optional.of(card));

        assertThatThrownBy(() -> studyService.submitReview(100L, 999L, new ReviewRequest(Rating.GOOD)))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void submitReviewThrowsNotFoundWhenCardMissing() {
        when(cardRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> studyService.submitReview(404L, 1L, new ReviewRequest(Rating.EASY)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private Card sampleCard(Long deckId, Long ownerId, Long cardId, int box) {
        User owner = new User();
        owner.setId(ownerId);

        Deck deck = new Deck();
        deck.setId(deckId);
        deck.setUser(owner);

        Card card = new Card();
        card.setId(cardId);
        card.setDeck(deck);
        card.setFrontText("Front");
        card.setBackText("Back");
        card.setBoxNumber(box);
        card.setNextReviewDate(LocalDate.of(2026, 12, 8));
        return card;
    }
}
