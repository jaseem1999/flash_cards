package com.harris.flashcards.repository;

import com.harris.flashcards.model.Card;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CardRepository extends JpaRepository<Card, Long> {

    Optional<Card> findByIdAndDeckUserId(Long id, Long userId);

    Optional<Card> findByIdAndDeckIdAndDeckUserId(Long id, Long deckId, Long userId);

    @Query("""
        SELECT c FROM Card c
        WHERE c.deck.id = :deckId
          AND c.deck.user.id = :userId
          AND (:boxNumber IS NULL OR c.boxNumber = :boxNumber)
          AND (:dueOnly = false OR c.nextReviewDate <= :today)
          AND (:search IS NULL OR :search = ''
               OR LOWER(c.frontText) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(c.backText) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(COALESCE(c.tags, '')) LIKE LOWER(CONCAT('%', :search, '%')))
        """)
    Page<Card> searchCards(@Param("deckId") Long deckId,
                           @Param("userId") Long userId,
                           @Param("search") String search,
                           @Param("boxNumber") Integer boxNumber,
                           @Param("dueOnly") boolean dueOnly,
                           @Param("today") LocalDate today,
                           Pageable pageable);

    @Query("""
        SELECT c FROM Card c
        WHERE c.deck.id = :deckId
          AND c.deck.user.id = :userId
          AND c.nextReviewDate <= :today
        ORDER BY c.nextReviewDate ASC, c.boxNumber ASC, c.id ASC
        """)
    Page<Card> findDueCards(@Param("deckId") Long deckId,
                            @Param("userId") Long userId,
                            @Param("today") LocalDate today,
                            Pageable pageable);

    long countByDeckId(Long deckId);

    long countByDeckIdAndNextReviewDateLessThanEqual(Long deckId, LocalDate date);

    @Query("""
        SELECT c.boxNumber, COUNT(c)
        FROM Card c
        WHERE c.deck.user.id = :userId
          AND (:deckId IS NULL OR c.deck.id = :deckId)
        GROUP BY c.boxNumber
        """)
    List<Object[]> countCardsByBox(@Param("userId") Long userId, @Param("deckId") Long deckId);

    @Query("""
        SELECT COUNT(c),
               COALESCE(SUM(CASE WHEN c.nextReviewDate <= :today THEN 1 ELSE 0 END), 0)
        FROM Card c
        WHERE c.deck.user.id = :userId
          AND (:deckId IS NULL OR c.deck.id = :deckId)
        """)
    List<Object[]> countTotalAndDue(@Param("userId") Long userId,
                                    @Param("deckId") Long deckId,
                                    @Param("today") LocalDate today);
}
