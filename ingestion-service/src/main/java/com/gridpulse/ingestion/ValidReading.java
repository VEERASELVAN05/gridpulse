package com.gridpulse.ingestion;

import java.time.Instant;
import java.util.UUID;

public record ValidReading(UUID readingId, String substationId, Instant ts,
                           double voltageKv, double currentA, double frequencyHz) {}