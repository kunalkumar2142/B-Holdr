package com.bholdr.transfer.service;

import com.bholdr.transfer.entity.SagaInstance;
import com.bholdr.transfer.entity.Transfer;
import com.bholdr.transfer.repository.SagaInstanceRepository;
import com.bholdr.transfer.repository.TransferRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SagaRecovery {

    private final SagaInstanceRepository sagaInstanceRepository;
    private final TransferRepository transferRepository;
    private final TransferService transferService;

    @Scheduled(fixedDelayString = "${saga.recovery-interval-ms:30000}")
    @Transactional
    public void resumeExpiredSagas() {
        Instant now = Instant.now();
        List<SagaInstance> expired = sagaInstanceRepository.findExpiredSagas(SagaInstance.Status.RUNNING, now);

        for (SagaInstance saga : expired) {
            UUID transferId = saga.getTransferId();
            log.info("Resuming expired saga: transferId={}, currentStep={}", transferId, saga.getCurrentStep());

            Transfer transfer = transferRepository.findById(transferId).orElse(null);
            if (transfer == null) {
                log.error("Saga has no transfer, marking STUCK: transferId={}", transferId);
                saga.setStatus(SagaInstance.Status.STUCK);
                sagaInstanceRepository.save(saga);
                continue;
            }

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
                case "CREDITED":
                    transferService.compensateFail(transferId);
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
        List<SagaInstance> running = sagaInstanceRepository.findByStatus(SagaInstance.Status.RUNNING);

        for (SagaInstance saga : running) {
            if (saga.getDeadlineAt().isBefore(now)) {
                log.error("Saga STUCK: transferId={} exceeded deadline", saga.getTransferId());
                saga.setStatus(SagaInstance.Status.STUCK);
                sagaInstanceRepository.save(saga);
            }
        }
    }
}