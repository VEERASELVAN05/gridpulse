package com.gridpulse.ingestion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

class ReadingValidatorTest {

    private final ReadingValidator validator = new ReadingValidator();

    private static final String GOOD = """
        {"reading_id":"b7e2c1a0-5d3f-4c8e-9a41-2f6d8e0b1c33","substation_id":"SS-003",
         "timestamp":"2026-12-05T10:15:30Z","voltage_kv":11.12,"current_a":312.4,"frequency_hz":49.98}
        """;

    @Test
    void acceptsValidReading() {
        ValidReading r = validator.validate(GOOD);
        assertEquals("SS-003", r.substationId());
        assertEquals(11.12, r.voltageKv(), 0.0001);
    }

    @Test
    void rejectsNotJson() {
        assertThrows(InvalidReadingException.class, () -> validator.validate("hello"));
    }

    @Test
    void rejectsMissingField() {
        assertThrows(InvalidReadingException.class,
                () -> validator.validate("{\"substation_id\":\"SS-001\"}"));
    }

    @Test
    void rejectsImpossibleVoltage() {
        String bad = GOOD.replace("11.12", "-5");
        assertThrows(InvalidReadingException.class, () -> validator.validate(bad));
    }

    @Test
    void rejectsBadTimestamp() {
        String bad = GOOD.replace("2026-12-05T10:15:30Z", "yesterday");
        assertThrows(InvalidReadingException.class, () -> validator.validate(bad));
    }
}