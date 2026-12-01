package com.gridpulse.ingestion;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReadingService {

    private final ReadingRepository repo;

    public ReadingService(ReadingRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public int saveAll(List<ValidReading> readings) {
        int inserted = 0;
        for (ValidReading r : readings) {
            inserted += repo.insertIgnore(r.readingId(), r.substationId(), r.ts(),
                    r.voltageKv(), r.currentA(), r.frequencyHz());
        }
        return inserted;
    }
}