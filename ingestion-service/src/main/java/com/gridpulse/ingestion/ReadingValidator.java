package com.gridpulse.ingestion;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class ReadingValidator {

    private final ObjectMapper mapper = new ObjectMapper();

    public ValidReading validate(String json) {
        if (json == null || json.isBlank()) {
            throw new InvalidReadingException("empty message");
        }
        JsonNode n;
        try {
            n = mapper.readTree(json);
        } catch (Exception e) {
            throw new InvalidReadingException("not valid JSON");
        }
        if (n == null || !n.isObject()) {
            throw new InvalidReadingException("not a JSON object");
        }

        UUID id;
        try {
            id = UUID.fromString(text(n, "reading_id"));
        } catch (IllegalArgumentException e) {
            throw new InvalidReadingException("reading_id is not a UUID");
        }
        String sub = text(n, "substation_id");
        if (sub.length() > 20) {
            throw new InvalidReadingException("substation_id too long");
        }
        Instant ts;
        try {
            ts = Instant.parse(text(n, "timestamp"));
        } catch (DateTimeParseException e) {
            throw new InvalidReadingException("timestamp not parsable");
        }

        double v = number(n, "voltage_kv");
        double c = number(n, "current_a");
        double f = number(n, "frequency_hz");

        if (v < 0 || v > 50) throw new InvalidReadingException("voltage out of physical range");
        if (c < 0 || c > 5000) throw new InvalidReadingException("current out of physical range");
        if (f < 40 || f > 60) throw new InvalidReadingException("frequency out of physical range");

        return new ValidReading(id, sub, ts, v, c, f);
    }

    private String text(JsonNode n, String field) {
        JsonNode x = n.get(field);
        if (x == null || x.isNull() || !x.isTextual() || x.asText().isBlank()) {
            throw new InvalidReadingException("missing or invalid field: " + field);
        }
        return x.asText();
    }

    private double number(JsonNode n, String field) {
        JsonNode x = n.get(field);
        if (x == null || !x.isNumber()) {
            throw new InvalidReadingException("missing or non-numeric field: " + field);
        }
        return x.asDouble();
    }
}