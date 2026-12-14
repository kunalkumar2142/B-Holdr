package com.bholdr.transfer.service;

import com.bholdr.transfer.entity.OutboxEvent;
import com.bholdr.transfer.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Log4j2
public class OutboxPublisher {

    private final OutboxEventRepository outboxRepository;

    @Transactional
    public void publish(OutboxEvent event) {
        OutboxEvent persisted = new OutboxEvent();
        persisted.setId(event.getId());
        persisted.setAggregateId(event.getAggregateId());
        persisted.setType(event.getType());
        persisted.setPayload(event.getPayload());
        persisted.setCreatedAt(event.getCreatedAt());
        outboxRepository.save(persisted);
        log.info("Outbox event published: type={}, aggregateId={}", event.getType(), event.getAggregateId());
    }

    @Transactional
    public List<OutboxEvent> getUnpublished() {
        return outboxRepository.findUnpublishedEvents();
    }

    @Transactional
    public void markPublished(UUID eventId) {
        OutboxEvent event = outboxRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Outbox event not found: " + eventId));
        event.setPublishedAt(java.time.Instant.now());
        outboxRepository.save(event);
        log.info("Outbox event marked published: {}", eventId);
    }
}