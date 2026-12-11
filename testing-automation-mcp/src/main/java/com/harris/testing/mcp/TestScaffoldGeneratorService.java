package com.harris.testing.mcp;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Generates tailored JUnit 5 + MockMvc (backend) and Vitest + Testing Library (frontend)
 * test scaffolds aligned with the LeitnerCards project conventions.
 */
public final class TestScaffoldGeneratorService {

    public Map<String, Object> generate(String layer, String targetName) {
        String normalizedLayer = layer == null ? "backend" : layer.trim().toLowerCase();
        String safeTarget = sanitizeIdentifier(targetName, "Sample");

        String code;
        String suggestedPath;
        if ("frontend".equals(normalizedLayer) || "vitest".equals(normalizedLayer) || "ui".equals(normalizedLayer)) {
            suggestedPath = "frontend/src/pages/" + safeTarget + ".test.jsx";
            code = buildFrontendVitestScaffold(safeTarget);
        } else {
            suggestedPath = "backend/src/test/java/com/harris/flashcards/" + safeTarget + "Test.java";
            code = buildBackendJUnitScaffold(safeTarget);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("layer", normalizedLayer);
        out.put("targetName", safeTarget);
        out.put("suggestedPath", suggestedPath);
        out.put("code", code);
        return out;
    }

    private String buildBackendJUnitScaffold(String targetName) {
        return """
                package com.harris.flashcards;

                import com.fasterxml.jackson.databind.ObjectMapper;
                import org.junit.jupiter.api.Test;
                import org.springframework.beans.factory.annotation.Autowired;
                import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
                import org.springframework.boot.test.context.SpringBootTest;
                import org.springframework.http.MediaType;
                import org.springframework.test.context.ActiveProfiles;
                import org.springframework.test.web.servlet.MockMvc;
                import org.springframework.test.web.servlet.MvcResult;

                import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
                import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
                import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
                import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

                @SpringBootTest
                @AutoConfigureMockMvc
                @ActiveProfiles("test")
                class %sTest {

                    @Autowired
                    private MockMvc mockMvc;

                    @Autowired
                    private ObjectMapper objectMapper;

                    @Test
                    void rejectsUnauthenticatedRequestWithApiErrorResponse() throws Exception {
                        mockMvc.perform(get("/api/decks"))
                                .andExpect(status().isUnauthorized())
                                .andExpect(jsonPath("$.status").value(401))
                                .andExpect(jsonPath("$.error").value("Unauthorized"));
                    }

                    @Test
                    void authenticatesSeededLearnerAndVerifiesExpectedBehavior() throws Exception {
                        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\\"email\\":\\"learner@flashcards.dev\\",\\"password\\":\\"Password123!\\"}"))
                                .andExpect(status().isOk())
                                .andReturn();

                        String token = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                                .get("token").asText();

                        mockMvc.perform(get("/api/auth/me")
                                        .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.email").value("learner@flashcards.dev"))
                                .andExpect(jsonPath("$.role").value("USER"));
                    }
                }
                """.formatted(targetName);
    }

    private String buildFrontendVitestScaffold(String targetName) {
        return """
                import { render, screen } from '@testing-library/react';
                import { MemoryRouter } from 'react-router-dom';
                import { describe, expect, it, vi } from 'vitest';
                import { %s } from './%s';

                vi.mock('../api/client', () => ({
                  api: {
                    listDecks: vi.fn().mockResolvedValue({ content: [], totalPages: 0, totalElements: 0 }),
                    getStats: vi.fn().mockResolvedValue({
                      totalCards: 0,
                      dueTodayCards: 0,
                      totalReviews: 0,
                      correctReviews: 0,
                      overallAccuracyPercent: 0,
                      currentStreakDays: 0,
                      cardsPerBox: [],
                      dailyReviews: [],
                    }),
                  },
                }));

                describe('%s', () => {
                  it('renders without crashing', async () => {
                    render(
                      <MemoryRouter>
                        <%s />
                      </MemoryRouter>
                    );

                    expect(document.body).toBeTruthy();
                  });
                });
                """.formatted(targetName, targetName, targetName, targetName);
    }

    private String sanitizeIdentifier(String raw, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String cleaned = raw.replaceAll("[^A-Za-z0-9_]", "");
        return cleaned.isEmpty() ? fallback : cleaned;
    }
}
