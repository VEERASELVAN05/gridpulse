package com.gridpulse.ingestion;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReadingRepository extends JpaRepository<Reading, Long> {

    @Modifying
    @Query(value = """
        INSERT INTO readings (reading_id, substation_id, ts, voltage_kv, current_a, frequency_hz)
        VALUES (:rid, :sid, :ts, :v, :c, :f)
        ON CONFLICT (reading_id) DO NOTHING
        """, nativeQuery = true)
    int insertIgnore(@Param("rid") UUID rid, @Param("sid") String sid, @Param("ts") Instant ts,
                     @Param("v") double v, @Param("c") double c, @Param("f") double f);
}