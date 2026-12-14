package com.bholdr.bank.controller;

import com.bholdr.bank.entity.BankGatewayCallback;
import com.bholdr.bank.repository.BankGatewayCallbackRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/mock/bank")
@RequiredArgsConstructor
public class BankGatewayMockController {

    private final BankGatewayCallbackRepository callbackRepository;

    @PostMapping("/topup/callback")
    public ResponseEntity<String> topupCallback(@Valid @RequestBody TopupCallbackRequest request) {
        BankGatewayCallback callback = new BankGatewayCallback();
        callback.setId(UUID.randomUUID());
        callback.setCallbackType("TOPUP_WITHDRAWAL");
        callback.setStatus(request.getStatus());
        callback.setTransactionId(request.getTransactionId());
        callback.setBankReference(request.getBankReference());
        callback.setProcessed(false);
        callbackRepository.save(callback);

        log.info("Top-up callback received: status={}, txn={}", request.getStatus(), request.getTransactionId());
        return ResponseEntity.ok("Callback received");
    }

    @PostMapping("/withdrawal/callback")
    public ResponseEntity<String> withdrawalCallback(@Valid @RequestBody WithdrawalCallbackRequest request) {
        BankGatewayCallback callback = new BankGatewayCallback();
        callback.setId(UUID.randomUUID());
        callback.setCallbackType("TOPUP_WITHDRAWAL");
        callback.setStatus(request.getStatus());
        callback.setTransactionId(request.getTransactionId());
        callback.setBankReference(request.getBankReference());
        callback.setProcessed(false);
        callbackRepository.save(callback);

        log.info("Withdrawal callback received: status={}, txn={}", request.getStatus(), request.getTransactionId());
        return ResponseEntity.ok("Callback received");
    }

    @GetMapping("/test/status/{status}")
    public ResponseEntity<String> testCallbackStatus(@PathVariable String status) {
        // Return a test callback for a specific status
        BankGatewayCallback callback = new BankGatewayCallback();
        callback.setId(UUID.randomUUID());
        callback.setCallbackType("TOPUP_WITHDRAWAL");
        callback.setStatus(status);
        callback.setTransactionId("test-txn-" + status);
        callback.setBankReference("ref-" + status);
        callback.setProcessed(false);
        callbackRepository.save(callback);

        return ResponseEntity.ok("Test callback created for status: " + status);
    }

    @GetMapping("/test/clear")
    public ResponseEntity<String> clearCallbacks() {
        callbackRepository.deleteAll();
        return ResponseEntity.ok("Callbacks cleared");
    }

    public record TopupCallbackRequest(String status, String transactionId, String bankReference) {}
    public record WithdrawalCallbackRequest(String status, String transactionId, String bankReference) {}
}