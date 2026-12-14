package com.bholdr.transfer;

import com.bholdr.transfer.entity.OutboxEvent;
import com.bholdr.transfer.repository.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
class OutboxIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("transfer_db")
            .withUsername("postgres")
            .withPassword("postgres");

    @Container
    static KafkaContainer kafka = new KafkaContainer("confluentinc/cp-kafka:7.5.0");

    @Autowired
    OutboxPublisher outboxPublisher;

    @Autowired
    OutboxEventRepository outboxRepository;

    @Test
    void testOutboxPublisher_savesEvent() {
        OutboxEvent event = new OutboxEvent();
        event.setId(UUID.randomUUID());
        event.setAggregateId(UUID.randomUUID());
        event.setType("TestEvent");
        event.setPayload("{\"test\":\"data\"}");

        outboxPublisher.publish(event);

        List<OutboxEvent> unpublished = outboxRepository.findUnpublishedEvents();
        assertEquals(1, unpublished.size());
        assertEquals("TestEvent", unpublished.get(0).getType());
    }

    @Test
    void testOutboxPublisher_markPublished() {
        OutboxEvent event = new OutboxEvent();
        event.setId(UUID.randomUUID());
        event.setAggregateId(UUID.randomUUID());
        event.setType("TestEvent2");
        event.setPayload("{\"test\":\"data2\"}");

        outboxPublisher.publish(event);
        outboxPublisher.markPublished(event.getId());

        OutboxEvent published = outboxRepository.findById(event.getId()).orElseThrow();
        assertNotNull(published.getPublishedAt());
    }
}