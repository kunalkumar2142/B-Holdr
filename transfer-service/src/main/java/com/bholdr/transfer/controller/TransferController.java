package com.bholdr.transfer.controller;

import com.bholdr.shared.events.StartTransferCommand;
import com.bholdr.transfer.entity.SagaInstance;
import com.bholdr.transfer.entity.Transfer;
import com.bholdr.transfer.repository.SagaInstanceRepository;
import com.bholdr.transfer.repository.TransferRepository;
import com.bholdr.transfer.service.TransferService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/transfers")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;
    private final TransferRepository transferRepository;
    private final SagaInstanceRepository sagaInstanceRepository;

    @PostMapping
    public ResponseEntity<String> initiateTransfer(@Valid @RequestBody InitiateTransferRequest request) {
        String transferId = transferService.startSaga(new StartTransferCommand(
                request.fromWalletId(),
                request.toWalletId(),
                request.amountMinor(),
                request.currency(),
                request.idempotencyKey()
        ));
        return ResponseEntity.status(202).body(transferId);
    }

    @GetMapping("/{id}")
    public ResponseEntity<TransferStatusResponse> getTransferStatus(@PathVariable UUID id) {
        Transfer transfer = transferRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Transfer not found: " + id));
        SagaInstance saga = sagaInstanceRepository.findByTransferId(id).orElse(null);
        return ResponseEntity.ok(new TransferStatusResponse(
                transfer.getId(),
                transfer.getStatus().name(),
                transfer.getFailureReason(),
                saga != null ? saga.getCurrentStep() : null
        ));
    }

    public record InitiateTransferRequest(UUID fromWalletId, UUID toWalletId, Long amountMinor, String currency, String idempotencyKey) {}
    public record TransferStatusResponse(UUID transferId, String status, String failureReason, String currentStep) {}
}