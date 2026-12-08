package com.harris.flashcards;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FlashcardsApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void rejectsUnauthenticatedAccessWithConsistent401Json() throws Exception {
        mockMvc.perform(get("/api/decks"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/decks"));
    }

    @Test
    void seededLearnerAndAdminAccountsAuthenticateAndEnforceRoleOnServer() throws Exception {
        String learnerToken = loginAndGetToken("learner@flashcards.dev", "Password123!");
        String adminToken = loginAndGetToken("admin@flashcards.dev", "Admin123!");

        mockMvc.perform(get("/api/decks")
                        .header("Authorization", "Bearer " + learnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.name=='Java & Spring Boot')].totalCards").value(5))
                .andExpect(jsonPath("$.content[?(@.name=='Java & Spring Boot')].dueTodayCards").value(3));

        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + learnerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(get("/api/admin/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").isNumber());
    }

    @Test
    void fullStudyFlowCsvImportValidationAndOwnershipEnforcement() throws Exception {
        String registerPayload = """
                {
                  "username": "new_tester",
                  "email": "new_tester@example.com",
                  "password": "Password123!"
                }
                """;

        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn();

        String userToken = objectMapper.readTree(regResult.getResponse().getContentAsString())
                .get("token").asText();

        // Create deck
        MvcResult deckRes = mockMvc.perform(post("/api/decks")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Integration Deck\",\"description\":\"Test deck\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long deckId = objectMapper.readTree(deckRes.getResponse().getContentAsString()).get("id").asLong();

        // Validation error returns 400 with fieldErrors
        mockMvc.perform(post("/api/decks/" + deckId + "/cards")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"frontText\":\"\",\"backText\":\"Answer\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.frontText").exists());

        // CSV import (2 valid rows, 1 invalid row)
        String csvContent = "front,back,tags\nQ1,A1,tag1\nQ2,A2,tag2\nBrokenRowOnly\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "cards.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/decks/" + deckId + "/cards/import")
                        .file(file)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedCount").value(2))
                .andExpect(jsonPath("$.skippedCount").value(1));

        // Fetch due cards
        MvcResult dueRes = mockMvc.perform(get("/api/decks/" + deckId + "/study/due")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andReturn();

        JsonNode dueJson = objectMapper.readTree(dueRes.getResponse().getContentAsString());
        long firstCardId = dueJson.get("content").get(0).get("id").asLong();

        // Submit GOOD review (Box 1 -> Box 2, +3 days)
        mockMvc.perform(post("/api/cards/" + firstCardId + "/review")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":\"GOOD\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.previousBox").value(1))
                .andExpect(jsonPath("$.newBox").value(2))
                .andExpect(jsonPath("$.intervalDays").value(3))
                .andExpect(jsonPath("$.remainingDueToday").value(1));

        // Stats verify review count & accuracy
        mockMvc.perform(get("/api/stats")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalReviews").value(1))
                .andExpect(jsonPath("$.overallAccuracyPercent").value(100.0))
                .andExpect(jsonPath("$.dueTodayCards").value(1))
                .andExpect(jsonPath("$.totalCards").value(2));

        // Ownership enforcement: another user cannot access this deck
        String learnerToken = loginAndGetToken("learner@flashcards.dev", "Password123!");
        mockMvc.perform(get("/api/decks/" + deckId)
                        .header("Authorization", "Bearer " + learnerToken))
                .andExpect(status().isForbidden());

        assertThat(deckId).isPositive();
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        String body = String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password);
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }
}
