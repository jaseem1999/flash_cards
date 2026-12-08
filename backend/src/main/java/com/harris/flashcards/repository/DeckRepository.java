package com.harris.flashcards.repository;

import com.harris.flashcards.model.Deck;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DeckRepository extends JpaRepository<Deck, Long> {

    Page<Deck> findByUserId(Long userId, Pageable pageable);

    Optional<Deck> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndNameIgnoreCase(Long userId, String name);

    boolean existsByUserIdAndNameIgnoreCaseAndIdNot(Long userId, String name, Long id);

    @Query("""
        SELECT d.id,
               COUNT(c.id),
               COALESCE(SUM(CASE WHEN c.nextReviewDate <= :today THEN 1 ELSE 0 END), 0)
        FROM Deck d
        LEFT JOIN Card c ON c.deck.id = d.id
        WHERE d.id IN :deckIds
        GROUP BY d.id
        """)
    List<Object[]> countCardsAndDueByDeckIds(@Param("deckIds") List<Long> deckIds,
                                             @Param("today") LocalDate today);
}
