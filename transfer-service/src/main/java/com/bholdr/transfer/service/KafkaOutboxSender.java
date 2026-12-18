package com.bholdr.transfer.service;

import com.bholdr.transfer.entity.OutboxEvent;
import com.bholdr.transfer.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class KafkaOutboxSender {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final OutboxEventRepository outboxRepository;

    @Transactional
    public void send(String topic, UUID eventId, Object payload) {
        kafkaTemplate.send(topic, eventId.toString(), payload);

        OutboxEvent event = outboxRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Outbox event not found: " + eventId));
        event.setPublishedAt(Instant.now());
        outboxRepository.save(event);
        log.info("Outbox event sent to Kafka and marked published: {}", eventId);
    }

    @Transactional
    public void processUnpublished(String topic) {
        List<OutboxEvent> unpublished = outboxRepository.findUnpublishedEvents();

        for (OutboxEvent event : unpublished) {
            try {
                kafkaTemplate.send(topic, event.getId().toString(), event.getPayload());
                event.setPublishedAt(Instant.now());
                outboxRepository.save(event);
                log.info("Processed unpublished outbox event: type={}", event.getType());
            } catch (Exception e) {
                log.error("Failed to process outbox event: {}", event.getId(), e);
            }
        }
    }
}