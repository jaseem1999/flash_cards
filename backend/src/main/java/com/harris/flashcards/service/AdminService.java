package com.harris.flashcards.service;

import com.harris.flashcards.dto.AdminOverviewResponse;
import com.harris.flashcards.repository.CardRepository;
import com.harris.flashcards.repository.DeckRepository;
import com.harris.flashcards.repository.ReviewLogRepository;
import com.harris.flashcards.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final DeckRepository deckRepository;
    private final CardRepository cardRepository;
    private final ReviewLogRepository reviewLogRepository;

    public AdminService(UserRepository userRepository,
                        DeckRepository deckRepository,
                        CardRepository cardRepository,
                        ReviewLogRepository reviewLogRepository) {
        this.userRepository = userRepository;
        this.deckRepository = deckRepository;
        this.cardRepository = cardRepository;
        this.reviewLogRepository = reviewLogRepository;
    }

    @Transactional(readOnly = true)
    public AdminOverviewResponse getOverview() {
        return new AdminOverviewResponse(
                userRepository.count(),
                deckRepository.count(),
                cardRepository.count(),
                reviewLogRepository.count()
        );
    }
}
