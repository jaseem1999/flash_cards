package com.harris.flashcards.service;

import com.harris.flashcards.dto.CardDtos.CardRequest;
import com.harris.flashcards.dto.CardDtos.CardResponse;
import com.harris.flashcards.dto.CardDtos.CsvImportResponse;
import com.harris.flashcards.exception.BadRequestException;
import com.harris.flashcards.exception.ForbiddenException;
import com.harris.flashcards.exception.ResourceNotFoundException;
import com.harris.flashcards.model.Card;
import com.harris.flashcards.model.Deck;
import com.harris.flashcards.repository.CardRepository;
import com.harris.flashcards.service.CsvCardParser.ParseResult;
import com.harris.flashcards.service.CsvCardParser.ParsedCardRow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class CardService {

    private final CardRepository cardRepository;
    private final DeckService deckService;
    private final LeitnerSchedulerService schedulerService;
    private final CsvCardParser csvCardParser;
    private final Clock clock;

    public CardService(CardRepository cardRepository,
                       DeckService deckService,
                       LeitnerSchedulerService schedulerService,
                       CsvCardParser csvCardParser,
                       Clock clock) {
        this.cardRepository = cardRepository;
        this.deckService = deckService;
        this.schedulerService = schedulerService;
        this.csvCardParser = csvCardParser;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<CardResponse> listCards(Long deckId,
                                        Long userId,
                                        String search,
                                        Integer boxNumber,
                                        boolean dueOnly,
                                        Pageable pageable) {
        deckService.getOwnedDeck(deckId, userId);
        if (boxNumber != null && (boxNumber < LeitnerSchedulerService.MIN_BOX || boxNumber > LeitnerSchedulerService.MAX_BOX)) {
            throw new BadRequestException("boxNumber must be between 1 and 4");
        }

        LocalDate today = LocalDate.now(clock);
        String normalizedSearch = search == null ? null : search.trim();
        return cardRepository.searchCards(deckId, userId, normalizedSearch, boxNumber, dueOnly, today, pageable)
                .map(card -> toResponse(card, today));
    }

    @Transactional(readOnly = true)
    public CardResponse getCard(Long deckId, Long cardId, Long userId) {
        Card card = getOwnedCard(deckId, cardId, userId);
        return toResponse(card, LocalDate.now(clock));
    }

    @Transactional
    public CardResponse createCard(Long deckId, Long userId, CardRequest request) {
        Deck deck = deckService.getOwnedDeck(deckId, userId);
        LocalDate today = LocalDate.now(clock);

        Card card = new Card();
        card.setDeck(deck);
        card.setFrontText(request.frontText().trim());
        card.setBackText(request.backText().trim());
        card.setTags(trimToNull(request.tags()));
        card.setBoxNumber(LeitnerSchedulerService.MIN_BOX);
        card.setNextReviewDate(today);

        Card saved = cardRepository.save(card);
        return toResponse(saved, today);
    }

    @Transactional
    public CardResponse updateCard(Long deckId, Long cardId, Long userId, CardRequest request) {
        Card card = getOwnedCard(deckId, cardId, userId);
        card.setFrontText(request.frontText().trim());
        card.setBackText(request.backText().trim());
        card.setTags(trimToNull(request.tags()));

        Card saved = cardRepository.save(card);
        return toResponse(saved, LocalDate.now(clock));
    }

    @Transactional
    public void deleteCard(Long deckId, Long cardId, Long userId) {
        Card card = getOwnedCard(deckId, cardId, userId);
        cardRepository.delete(card);
    }

    @Transactional
    public CsvImportResponse importCsv(Long deckId, Long userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select a non-empty CSV file");
        }
        Deck deck = deckService.getOwnedDeck(deckId, userId);
        LocalDate today = LocalDate.now(clock);

        ParseResult parsed;
        try {
            parsed = csvCardParser.parse(file.getInputStream());
        } catch (IOException ex) {
            throw new BadRequestException("Could not read uploaded CSV file");
        }

        List<Card> toSave = new ArrayList<>(parsed.rows().size());
        for (ParsedCardRow row : parsed.rows()) {
            Card card = new Card();
            card.setDeck(deck);
            card.setFrontText(row.frontText());
            card.setBackText(row.backText());
            card.setTags(row.tags());
            card.setBoxNumber(LeitnerSchedulerService.MIN_BOX);
            card.setNextReviewDate(today);
            toSave.add(card);
        }

        if (!toSave.isEmpty()) {
            cardRepository.saveAll(toSave);
        }

        return new CsvImportResponse(
                deck.getId(),
                toSave.size(),
                parsed.errors().size(),
                parsed.errors()
        );
    }

    @Transactional(readOnly = true)
    public Card getOwnedCard(Long deckId, Long cardId, Long userId) {
        deckService.getOwnedDeck(deckId, userId);
        Card card = cardRepository.findById(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Card not found: " + cardId));
        if (!card.getDeck().getId().equals(deckId) || !card.getDeck().getUser().getId().equals(userId)) {
            throw new ForbiddenException("Card does not belong to this deck");
        }
        return card;
    }

    private CardResponse toResponse(Card card, LocalDate today) {
        return new CardResponse(
                card.getId(),
                card.getDeck().getId(),
                card.getFrontText(),
                card.getBackText(),
                card.getTags(),
                card.getBoxNumber(),
                card.getNextReviewDate(),
                schedulerService.isDue(card.getNextReviewDate(), today),
                card.getLastReviewedAt(),
                card.getReviewCount(),
                card.getLapseCount(),
                card.getCreatedAt(),
                card.getUpdatedAt()
        );
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
