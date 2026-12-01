package com.gridpulse.ingestion;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Testcontainers
class IngestionIT {

    @Container
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    @Container
    static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16")
            .withInitScript("init.sql");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
    }

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void duplicateMessagesAreStoredOnce() throws Exception {
        String id = UUID.randomUUID().toString();
        String json = "{\"reading_id\":\"" + id + "\",\"substation_id\":\"SS-001\","
                + "\"timestamp\":\"2026-12-05T10:15:30Z\",\"voltage_kv\":11.0,"
                + "\"current_a\":250,\"frequency_hz\":50.0}";

        try (var p = new KafkaProducer<String, String>(Map.of(
                "bootstrap.servers", kafka.getBootstrapServers(),
                "key.serializer", StringSerializer.class.getName(),
                "value.serializer", StringSerializer.class.getName()))) {
            p.send(new ProducerRecord<>("grid.readings", "SS-001", json)).get();
            p.send(new ProducerRecord<>("grid.readings", "SS-001", json)).get();
        }

        Thread.sleep(8000);
        Integer n = jdbc.queryForObject("select count(*) from readings where reading_id = ?::uuid",
                Integer.class, id);
        assertEquals(1, n);
    }
}