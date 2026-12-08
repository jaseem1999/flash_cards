package com.harris.flashcards.service;

import com.harris.flashcards.dto.DeckDtos.DeckRequest;
import com.harris.flashcards.dto.DeckDtos.DeckResponse;
import com.harris.flashcards.exception.ConflictException;
import com.harris.flashcards.exception.ForbiddenException;
import com.harris.flashcards.exception.ResourceNotFoundException;
import com.harris.flashcards.model.Deck;
import com.harris.flashcards.model.User;
import com.harris.flashcards.repository.CardRepository;
import com.harris.flashcards.repository.DeckRepository;
import com.harris.flashcards.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DeckService {

    private final DeckRepository deckRepository;
    private final CardRepository cardRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public DeckService(DeckRepository deckRepository,
                       CardRepository cardRepository,
                       UserRepository userRepository,
                       Clock clock) {
        this.deckRepository = deckRepository;
        this.cardRepository = cardRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<DeckResponse> listDecks(Long userId, Pageable pageable) {
        Page<Deck> page = deckRepository.findByUserId(userId, pageable);
        List<Long> deckIds = page.getContent().stream().map(Deck::getId).toList();
        if (deckIds.isEmpty()) {
            return page.map(d -> toResponse(d, 0L, 0L));
        }

        LocalDate today = LocalDate.now(clock);
        Map<Long, long[]> countsByDeck = new HashMap<>();
        for (Object[] row : deckRepository.countCardsAndDueByDeckIds(deckIds, today)) {
            Long deckId = ((Number) row[0]).longValue();
            long total = ((Number) row[1]).longValue();
            long due = ((Number) row[2]).longValue();
            countsByDeck.put(deckId, new long[]{total, due});
        }

        return page.map(deck -> {
            long[] counts = countsByDeck.getOrDefault(deck.getId(), new long[]{0L, 0L});
            return toResponse(deck, counts[0], counts[1]);
        });
    }

    @Transactional(readOnly = true)
    public DeckResponse getDeck(Long deckId, Long userId) {
        Deck deck = getOwnedDeck(deckId, userId);
        return toResponseWithLiveCounts(deck);
    }

    @Transactional
    public DeckResponse createDeck(Long userId, DeckRequest request) {
        String name = request.name().trim();
        if (deckRepository.existsByUserIdAndNameIgnoreCase(userId, name)) {
            throw new ConflictException("You already have a deck named '" + name + "'");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Deck deck = new Deck();
        deck.setUser(user);
        deck.setName(name);
        deck.setDescription(trimToNull(request.description()));

        Deck saved = deckRepository.save(deck);
        return toResponse(saved, 0L, 0L);
    }

    @Transactional
    public DeckResponse updateDeck(Long deckId, Long userId, DeckRequest request) {
        Deck deck = getOwnedDeck(deckId, userId);
        String name = request.name().trim();
        if (deckRepository.existsByUserIdAndNameIgnoreCaseAndIdNot(userId, name, deckId)) {
            throw new ConflictException("You already have another deck named '" + name + "'");
        }

        deck.setName(name);
        deck.setDescription(trimToNull(request.description()));
        Deck saved = deckRepository.save(deck);
        return toResponseWithLiveCounts(saved);
    }

    @Transactional
    public void deleteDeck(Long deckId, Long userId) {
        Deck deck = getOwnedDeck(deckId, userId);
        deckRepository.delete(deck);
    }

    @Transactional(readOnly = true)
    public Deck getOwnedDeck(Long deckId, Long userId) {
        Deck deck = deckRepository.findById(deckId)
                .orElseThrow(() -> new ResourceNotFoundException("Deck not found: " + deckId));
        if (!deck.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You do not have access to this deck");
        }
        return deck;
    }

    private DeckResponse toResponseWithLiveCounts(Deck deck) {
        LocalDate today = LocalDate.now(clock);
        long total = cardRepository.countByDeckId(deck.getId());
        long due = cardRepository.countByDeckIdAndNextReviewDateLessThanEqual(deck.getId(), today);
        return toResponse(deck, total, due);
    }

    private DeckResponse toResponse(Deck deck, long totalCards, long dueTodayCards) {
        return new DeckResponse(
                deck.getId(),
                deck.getName(),
                deck.getDescription(),
                totalCards,
                dueTodayCards,
                deck.getCreatedAt(),
                deck.getUpdatedAt()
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
