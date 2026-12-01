package com.gridpulse.ingestion;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

@Component
public class ReadingConsumer {

    private static final Logger log = LoggerFactory.getLogger(ReadingConsumer.class);
    private static final String DLQ = "grid.readings.dlq";

    private final ReadingValidator validator;
    private final ReadingService service;
    private final KafkaTemplate<String, String> kafka;

    public ReadingConsumer(ReadingValidator validator, ReadingService service,
                           KafkaTemplate<String, String> kafka) {
        this.validator = validator;
        this.service = service;
        this.kafka = kafka;
    }

    @KafkaListener(topics = "grid.readings")
    public void onBatch(List<ConsumerRecord<String, String>> records, Acknowledgment ack) throws Exception {
        long start = System.currentTimeMillis();
        List<ValidReading> valid = new ArrayList<>();
        int bad = 0;

        for (ConsumerRecord<String, String> r : records) {
            try {
                valid.add(validator.validate(r.value()));
            } catch (InvalidReadingException e) {
                bad++;
                ProducerRecord<String, String> pr =
                        new ProducerRecord<>(DLQ, r.value() == null ? "" : r.value());
                pr.headers().add("error", e.getMessage().getBytes(StandardCharsets.UTF_8));
                kafka.send(pr).get(10, TimeUnit.SECONDS);
            }
        }

        int inserted = service.saveAll(valid);
        ack.acknowledge(); // commit offsets only after the DB write succeeded

        log.info("batch size={} inserted={} duplicates={} dlq={} latencyMs={}",
                records.size(), inserted, valid.size() - inserted, bad,
                System.currentTimeMillis() - start);
    }
}