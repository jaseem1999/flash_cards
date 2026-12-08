package com.harris.flashcards.service;

import com.harris.flashcards.dto.DeckDtos.DeckRequest;
import com.harris.flashcards.exception.ConflictException;
import com.harris.flashcards.exception.ForbiddenException;
import com.harris.flashcards.model.Deck;
import com.harris.flashcards.model.User;
import com.harris.flashcards.repository.CardRepository;
import com.harris.flashcards.repository.DeckRepository;
import com.harris.flashcards.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeckServiceTest {

    @Mock
    private DeckRepository deckRepository;
    @Mock
    private CardRepository cardRepository;
    @Mock
    private UserRepository userRepository;

    private DeckService deckService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC);
        deckService = new DeckService(deckRepository, cardRepository, userRepository, clock);
    }

    @Test
    void createDeckThrowsConflictWhenNameAlreadyExistsForUser() {
        when(deckRepository.existsByUserIdAndNameIgnoreCase(1L, "Java Core")).thenReturn(true);

        assertThatThrownBy(() -> deckService.createDeck(1L, new DeckRequest("Java Core", "desc")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void getOwnedDeckThrowsForbiddenWhenOwnedByDifferentUser() {
        User owner = new User();
        owner.setId(2L);
        Deck deck = new Deck();
        deck.setId(5L);
        deck.setUser(owner);

        when(deckRepository.findById(5L)).thenReturn(Optional.of(deck));

        assertThatThrownBy(() -> deckService.getOwnedDeck(5L, 1L))
                .isInstanceOf(ForbiddenException.class);
    }
}
