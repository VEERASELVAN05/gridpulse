package com.gridpulse.ingestion;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "readings")
public class Reading {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reading_id")
    private UUID readingId;

    @Column(name = "substation_id")
    private String substationId;

    private Instant ts;

    @Column(name = "voltage_kv")
    private Double voltageKv;

    @Column(name = "current_a")
    private Double currentA;

    @Column(name = "frequency_hz")
    private Double frequencyHz;

    protected Reading() {}
}