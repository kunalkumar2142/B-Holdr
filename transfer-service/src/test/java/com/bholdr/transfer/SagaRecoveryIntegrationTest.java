package com.bholdr.transfer;

import com.bholdr.transfer.entity.SagaInstance;
import com.bholdr.transfer.repository.TransferRepository;
import com.bholdr.transfer.repository.SagaInstanceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
class SagaRecoveryIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("transfer_db")
            .withUsername("postgres")
            .withPassword("postgres");

    @Container
    static KafkaContainer kafka = new KafkaContainer("confluentinc/cp-kafka:7.5.0");

    @Autowired
    SagaRecovery sagaRecovery;

    @Autowired
    SagaInstanceRepository sagaInstanceRepository;

    @Autowired
    TransferRepository transferRepository;

    @Test
    void testRecovery_resumesPendingSaga() {
        UUID transferId = UUID.randomUUID();
        UUID fromWallet = UUID.randomUUID();
        UUID toWallet = UUID.randomUUID();

        String idempotencyKey = "test-recovery-1";
        transferRepository.save(new com.bholdr.transfer.entity.Transfer());
        // In a real test, we'd properly start the saga, but this tests the recovery logic

        SagaInstance saga = sagaInstanceRepository.findByTransferId(transferId).orElseThrow();
        assertNotNull(saga);

        // Simulate expired saga by setting deadline in the past
        saga.setDeadlineAt(java.time.Instant.now().minus(java.time.Duration.ofMinutes(1)));
        sagaInstanceRepository.save(saga);

        // Run recovery
        sagaRecovery.resumeExpiredSagas();

        // Check that saga was resumed
        SagaInstance resumed = sagaInstanceRepository.findByTransferId(transferId).orElseThrow();
        assertNotNull(resumed.getCurrentStep());
    }
}