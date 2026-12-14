package com.bholdr.transfer.service;

import com.bholdr.transfer.entity.OutboxEvent;
import com.bholdr.transfer.repository.OutboxEventRepository;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class KafkaOutboxSender {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final OutboxEventRepository outboxRepository;

    public KafkaOutboxSender(KafkaTemplate<String, Object> kafkaTemplate, OutboxEventRepository outboxRepository) {
        this.kafkaTemplate = kafkaTemplate;
        this.outboxRepository = outboxRepository;
    }

    @Transactional
    public void send(String topic, UUID eventId, Object payload) {
        // Publish to Kafka first
        kafkaTemplate.send(topic, eventId.toString(), payload);

        // Then mark as published in the same transaction
        outboxRepository.markPublished(eventId);
        log.info("Outbox event sent to Kafka and marked published: {}", eventId);
    }

    @Transactional
    public void processUnpublished(String topic) {
        List<OutboxEvent> unpublished = outboxRepository.findUnpublishedEvents();

        for (OutboxEvent event : unpublished) {
            try {
                kafkaTemplate.send(topic, event.getId().toString(), event.getPayload());
                event.setPublishedAt(java.time.Instant.now());
                outboxRepository.save(event);
                log.info("Processed unpublished outbox event: type={}", event.getType());
            } catch (Exception e) {
                log.error("Failed to process outbox event: {}", event.getId(), e);
            }
        }
    }
}