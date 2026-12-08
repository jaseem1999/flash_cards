package com.harris.flashcards.service;

import com.harris.flashcards.dto.StudyDtos.ReviewRequest;
import com.harris.flashcards.dto.StudyDtos.ReviewResponse;
import com.harris.flashcards.dto.StudyDtos.StudyCardDto;
import com.harris.flashcards.exception.ForbiddenException;
import com.harris.flashcards.exception.ResourceNotFoundException;
import com.harris.flashcards.model.Card;
import com.harris.flashcards.model.Deck;
import com.harris.flashcards.model.Rating;
import com.harris.flashcards.model.ReviewLog;
import com.harris.flashcards.repository.CardRepository;
import com.harris.flashcards.repository.ReviewLogRepository;
import com.harris.flashcards.service.LeitnerSchedulerService.ScheduleDecision;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
public class StudyService {

    private final CardRepository cardRepository;
    private final ReviewLogRepository reviewLogRepository;
    private final DeckService deckService;
    private final LeitnerSchedulerService schedulerService;
    private final Clock clock;

    public StudyService(CardRepository cardRepository,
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
    public Page<StudyCardDto> getDueCards(Long deckId, Long userId, Pageable pageable) {
        deckService.getOwnedDeck(deckId, userId);
        LocalDate today = LocalDate.now(clock);
        return cardRepository.findDueCards(deckId, userId, today, pageable)
                .map(card -> new StudyCardDto(
                        card.getId(),
                        card.getDeck().getId(),
                        card.getFrontText(),
                        card.getBackText(),
                        card.getTags(),
                        card.getBoxNumber(),
                        card.getNextReviewDate(),
                        card.getReviewCount(),
                        card.getLapseCount(),
                        schedulerService.previewIntervals(card.getBoxNumber())
                ));
    }

    @Transactional
    public ReviewResponse submitReview(Long cardId, Long userId, ReviewRequest request) {
        Card card = cardRepository.findById(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Card not found: " + cardId));
        Deck deck = card.getDeck();
        if (!deck.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You do not have access to this card");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();

        ScheduleDecision decision = schedulerService.schedule(card.getBoxNumber(), request.rating(), today);

        card.setBoxNumber(decision.newBox());
        card.setNextReviewDate(decision.nextReviewDate());
        card.setLastReviewedAt(now);
        card.setReviewCount(card.getReviewCount() + 1);
        if (request.rating() == Rating.AGAIN) {
            card.setLapseCount(card.getLapseCount() + 1);
        }
        cardRepository.save(card);

        ReviewLog log = new ReviewLog();
        log.setUser(deck.getUser());
        log.setDeck(deck);
        log.setCard(card);
        log.setRating(request.rating());
        log.setPreviousBox(decision.previousBox());
        log.setNewBox(decision.newBox());
        log.setIntervalDays(decision.intervalDays());
        log.setReviewedDate(today);
        log.setReviewedAt(now);
        reviewLogRepository.save(log);

        long remainingDue = cardRepository.countByDeckIdAndNextReviewDateLessThanEqual(deck.getId(), today);

        return new ReviewResponse(
                card.getId(),
                deck.getId(),
                request.rating(),
                decision.previousBox(),
                decision.newBox(),
                decision.intervalDays(),
                decision.nextReviewDate(),
                remainingDue
        );
    }
}
