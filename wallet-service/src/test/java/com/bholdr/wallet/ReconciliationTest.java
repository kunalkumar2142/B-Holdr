package com.bholdr.wallet;

import com.bholdr.wallet.entity.LedgerEntry;
import com.bholdr.wallet.entity.Wallet;
import com.bholdr.wallet.repository.LedgerEntryRepository;
import com.bholdr.wallet.repository.WalletRepository;
import com.bholdr.wallet.service.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ReconciliationTest {

    @Autowired
    WalletService walletService;

    @Autowired
    WalletRepository walletRepository;

    @Autowired
    LedgerEntryRepository ledgerEntryRepository;

    @Test
    void testBalanceReconciliation_afterOperations() {
        UUID userId = UUID.randomUUID();
        Wallet wallet = walletService.createWallet(userId, "INR");
        UUID walletId = wallet.getId();
        UUID transferId = UUID.randomUUID();

        // Post debit entry
        walletService.postDebitEntry(walletId, transferId, 5000L, "INR");

        // Credit some amount
        var holdReply = walletService.placeHold(new com.bholdr.shared.events.PlaceHoldCommand(transferId, walletId, 3000L, "test-1"));
        walletService.creditWallet(new com.bholdr.shared.events.CreditWalletCommand(transferId, walletId, 3000L, "INR", "test-2", holdReply.getHoldId()));

        // Check that balance is consistent
        Long cachedBalance = walletService.getBalance(walletId);
        Long ledgerBalance = ledgerEntryRepository.calculateBalanceFromLedger(walletId);

        assertEquals(cachedBalance, ledgerBalance, "Cached balance should match ledger sum");
    }
}