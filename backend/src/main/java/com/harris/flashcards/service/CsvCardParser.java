package com.harris.flashcards.service;

import com.harris.flashcards.dto.CardDtos.CsvImportError;
import com.harris.flashcards.exception.BadRequestException;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Component
public class CsvCardParser {

    public record ParsedCardRow(String frontText, String backText, String tags) {}

    public record ParseResult(List<ParsedCardRow> rows, List<CsvImportError> errors) {}

    public ParseResult parse(InputStream inputStream) {
        if (inputStream == null) {
            throw new BadRequestException("CSV file is required");
        }

        List<ParsedCardRow> rows = new ArrayList<>();
        List<CsvImportError> errors = new ArrayList<>();

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setTrim(true)
                .setIgnoreEmptyLines(true)
                .get();

        try (Reader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8);
             CSVParser parser = format.parse(reader)) {

            boolean checkedHeader = false;
            for (CSVRecord record : parser) {
                long lineNumber = record.getRecordNumber();

                if (!checkedHeader) {
                    checkedHeader = true;
                    if (isHeaderRow(record)) {
                        continue;
                    }
                }

                if (record.size() < 2) {
                    errors.add(new CsvImportError(lineNumber, "Expected at least 2 columns (front, back)"));
                    continue;
                }

                String front = stripBom(record.get(0)).trim();
                String back = record.get(1).trim();
                String tags = record.size() >= 3 ? record.get(2).trim() : null;
                if (tags != null && tags.isEmpty()) {
                    tags = null;
                }

                if (front.isEmpty()) {
                    errors.add(new CsvImportError(lineNumber, "Front text must not be empty"));
                    continue;
                }
                if (back.isEmpty()) {
                    errors.add(new CsvImportError(lineNumber, "Back text must not be empty"));
                    continue;
                }
                if (front.length() > 2000 || back.length() > 2000) {
                    errors.add(new CsvImportError(lineNumber, "Front or back text exceeds 2000 characters"));
                    continue;
                }
                if (tags != null && tags.length() > 255) {
                    errors.add(new CsvImportError(lineNumber, "Tags exceed 255 characters"));
                    continue;
                }

                rows.add(new ParsedCardRow(front, back, tags));
            }
        } catch (IOException | IllegalArgumentException ex) {
            throw new BadRequestException("Unable to parse CSV file: " + ex.getMessage());
        }

        return new ParseResult(rows, errors);
    }

    private boolean isHeaderRow(CSVRecord record) {
        if (record.size() < 2) {
            return false;
        }
        String first = stripBom(record.get(0)).trim().toLowerCase();
        String second = record.get(1).trim().toLowerCase();
        return ("front".equals(first) || "front_text".equals(first) || "question".equals(first))
                && ("back".equals(second) || "back_text".equals(second) || "answer".equals(second));
    }

    private String stripBom(String value) {
        if (value != null && !value.isEmpty() && value.charAt(0) == '\uFEFF') {
            return value.substring(1);
        }
        return value == null ? "" : value;
    }
}
