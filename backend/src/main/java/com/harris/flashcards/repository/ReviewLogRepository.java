package com.harris.flashcards.repository;

import com.harris.flashcards.model.ReviewLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ReviewLogRepository extends JpaRepository<ReviewLog, Long> {

    @Query("""
        SELECT r.reviewedDate,
               COUNT(r),
               COALESCE(SUM(CASE WHEN r.rating IN (com.harris.flashcards.model.Rating.GOOD, com.harris.flashcards.model.Rating.EASY) THEN 1 ELSE 0 END), 0)
        FROM ReviewLog r
        WHERE r.user.id = :userId
          AND (:deckId IS NULL OR r.deck.id = :deckId)
          AND r.reviewedDate >= :startDate
        GROUP BY r.reviewedDate
        ORDER BY r.reviewedDate ASC
        """)
    List<Object[]> findDailyStats(@Param("userId") Long userId,
                                  @Param("deckId") Long deckId,
                                  @Param("startDate") LocalDate startDate);

    @Query("""
        SELECT COUNT(r),
               COALESCE(SUM(CASE WHEN r.rating IN (com.harris.flashcards.model.Rating.GOOD, com.harris.flashcards.model.Rating.EASY) THEN 1 ELSE 0 END), 0)
        FROM ReviewLog r
        WHERE r.user.id = :userId
          AND (:deckId IS NULL OR r.deck.id = :deckId)
        """)
    List<Object[]> countTotalAndCorrect(@Param("userId") Long userId, @Param("deckId") Long deckId);

    @Query("""
        SELECT DISTINCT r.reviewedDate
        FROM ReviewLog r
        WHERE r.user.id = :userId
        ORDER BY r.reviewedDate DESC
        """)
    List<LocalDate> findDistinctReviewedDatesDesc(@Param("userId") Long userId);
}
