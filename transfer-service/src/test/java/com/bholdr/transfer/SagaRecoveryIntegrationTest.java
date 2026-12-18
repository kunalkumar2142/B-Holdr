package com.bholdr.transfer;

import com.bholdr.shared.events.StartTransferCommand;
import com.bholdr.transfer.entity.SagaInstance;
import com.bholdr.transfer.repository.SagaInstanceRepository;
import com.bholdr.transfer.repository.TransferRepository;
import com.bholdr.transfer.service.SagaRecovery;
import com.bholdr.transfer.service.TransferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.time.Instant;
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
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.5.0"));

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @Autowired
    SagaRecovery sagaRecovery;

    @Autowired
    TransferService transferService;

    @Autowired
    SagaInstanceRepository sagaInstanceRepository;

    @Autowired
    TransferRepository transferRepository;

    @Test
    void testRecovery_resumesExpiredSaga() {
        UUID fromWallet = UUID.randomUUID();
        UUID toWallet = UUID.randomUUID();

        String transferId = transferService.startSaga(
                new StartTransferCommand(fromWallet, toWallet, 100L, "INR", "test-recovery-1"));

        SagaInstance saga = sagaInstanceRepository.findByTransferId(UUID.fromString(transferId)).orElseThrow();
        saga.setCurrentStep("FUNDS_HELD");
        saga.setDeadlineAt(Instant.now().minus(Duration.ofMinutes(1)));
        sagaInstanceRepository.save(saga);

        sagaRecovery.resumeExpiredSagas();

        SagaInstance resumed = sagaInstanceRepository.findByTransferId(UUID.fromString(transferId)).orElseThrow();
        assertNotNull(resumed.getCurrentStep());
    }
}