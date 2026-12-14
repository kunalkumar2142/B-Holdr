package com.bholdr.transfer.service;

import com.bholdr.transfer.entity.SagaInstance;
import com.bholdr.transfer.repository.SagaInstanceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j2.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class SagaRecovery {

    private final SagaInstanceRepository sagaInstanceRepository;
    private final TransferService transferService;

    @Scheduled(fixedDelayString = "${saga.recovery-interval-ms:30000}")
    @Transactional
    public void resumeExpiredSagas() {
        Instant now = Instant.now();
        List<SagaInstance> expired = sagaInstanceRepository.findExpiredSagas(SagaInstance.Status.RUNNING, now);

        for (SagaInstance saga : expired) {
            UUID transferId = saga.getTransferId();
            log.info("Resuming expired saga: transferId={}, currentStep={}", transferId, saga.getCurrentStep());

            Transfer transfer = transferService.transferRepository.findById(transferId)
                    .orElseThrow();

            switch (saga.getCurrentStep()) {
                case "PENDING":
                    transferService.startSaga(new com.bholdr.shared.events.StartTransferCommand(
                            transfer.getFromWallet(), transfer.getToWallet(), transfer.getAmountMinor(),
                            transfer.getCurrency(), "recovery-" + transferId));
                    break;
                case "RISK_APPROVED":
                    transferService.placeHold(transferId);
                    break;
                case "FUNDS_HELD":
                    transferService.riskApprove(transferId);
                    break;
                default:
                    log.warn("No resume handler for step: {}", saga.getCurrentStep());
            }
        }
    }

    @Scheduled(fixedDelayString = "${saga.recovery-interval-ms:30000}")
    @Transactional
    public void checkStuckSagas() {
        Instant now = Instant.now();
        List<SagaInstance> stuck = sagaInstanceRepository.findByStatus(SagaInstance.Status.RUNNING);

        for (SagaInstance saga : stuck) {
            if (saga.getDeadlineAt().isBefore(now)) {
                log.error("Saga STUCK: transferId={} exceeded deadline", saga.getTransferId());
                // Mark as stuck and alert for manual review
                saga.setStatus(SagaInstance.Status.STUCK);
                sagaInstanceRepository.save(saga);
            }
        }
    }
}