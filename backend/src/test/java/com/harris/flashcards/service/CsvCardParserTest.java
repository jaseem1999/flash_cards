package com.harris.flashcards.service;

import com.harris.flashcards.exception.BadRequestException;
import com.harris.flashcards.service.CsvCardParser.ParseResult;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvCardParserTest {

    private final CsvCardParser parser = new CsvCardParser();

    @Test
    void parsesValidCsvWithHeaderAndQuotedFields() {
        String csv = "\uFEFFfront,back,tags\n"
                + "\"What is HTTP 409?\",\"Conflict, e.g. duplicate name\",\"http,rest\"\n"
                + "What is JWT?,JSON Web Token,auth\n";

        ParseResult result = parser.parse(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));

        assertThat(result.errors()).isEmpty();
        assertThat(result.rows()).hasSize(2);
        assertThat(result.rows().get(0).frontText()).isEqualTo("What is HTTP 409?");
        assertThat(result.rows().get(0).backText()).isEqualTo("Conflict, e.g. duplicate name");
        assertThat(result.rows().get(0).tags()).isEqualTo("http,rest");
        assertThat(result.rows().get(1).tags()).isEqualTo("auth");
    }

    @Test
    void collectsLineErrorsForMalformedRowsWithoutDroppingValidOnes() {
        String csv = "front,back\n"
                + "Valid Q,Valid A\n"
                + "OnlyOneColumn\n"
                + ",Missing front\n"
                + "Missing back,\n";

        ParseResult result = parser.parse(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));

        assertThat(result.rows()).hasSize(1);
        assertThat(result.errors()).hasSize(3);
        assertThat(result.errors().get(0).lineNumber()).isEqualTo(3);
        assertThat(result.errors().get(1).lineNumber()).isEqualTo(4);
        assertThat(result.errors().get(2).lineNumber()).isEqualTo(5);
    }

    @Test
    void throwsBadRequestWhenInputStreamIsNull() {
        assertThatThrownBy(() -> parser.parse(null))
                .isInstanceOf(BadRequestException.class);
    }
}
