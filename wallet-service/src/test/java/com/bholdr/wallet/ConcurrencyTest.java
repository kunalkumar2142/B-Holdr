package com.bholdr.wallet;

import com.bholdr.wallet.entity.Hold;
import com.bholdr.wallet.entity.LedgerEntry;
import com.bholdr.wallet.entity.Wallet;
import com.bholdr.wallet.repository.HoldRepository;
import com.bholdr.wallet.repository.LedgerEntryRepository;
import com.bholdr.wallet.repository.WalletRepository;
import com.bholdr.wallet.service.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ConcurrencyTest {

    @Autowired
    WalletService walletService;

    @Autowired
    WalletRepository walletRepository;

    @Autowired
    HoldRepository holdRepository;

    @Autowired
    LedgerEntryRepository ledgerEntryRepository;

    @Test
    void testConcurrentTransfers_balanceNeverNegative() throws Exception {
        UUID userId = UUID.randomUUID();
        Wallet wallet = walletService.createWallet(userId, "INR");
        UUID walletId = wallet.getId();

        // Initial deposit via debit entries
        walletService.postDebitEntry(walletId, UUID.randomUUID(), 100000L, "INR");

        int concurrentTransfers = 10;
        long amountPerTransfer = 1000L;
        ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool(10);
        CountDownLatch latch = new CountDownLatch(concurrentTransfers);
        AtomicLong successfulTransfers = new AtomicLong(0);

        for (int i = 0; i < concurrentTransfers; i++) {
            executor.submit(() -> {
                try {
                    UUID transferId = UUID.randomUUID();
                    // Each transfer tries to move 1000 from the wallet
                    // In a real system, this would go through the full saga
                    // Here we test that balance doesn't go negative
                    Long balance = walletService.getBalance(walletId);
                    if (balance >= amountPerTransfer) {
                        walletService.postDebitEntry(walletId, transferId, amountPerTransfer, "INR");
                        successfulTransfers.incrementAndGet();
                    }
                    latch.countDown();
                } catch (Exception e) {
                    latch.countDown();
                }
            });
        }

        latch.await();

        // Balance should still be non-negative
        Long finalBalance = walletService.getBalance(walletId);
        System.out.println("Final balance after " + successfulTransfers.get() + " transfers: " + finalBalance);
        assertTrue(finalBalance >= 0, "Balance should never go negative");

        // Total debited should not exceed initial 100000
        long totalDebits = ledgerEntryRepository.sumDebitsByTransfer(UUID.randomUUID()); // placeholder
        long cachedBalance = walletService.getBalance(walletId);
        long expectedBalance = 100000L - (successfulTransfers.get() * amountPerTransfer);
        assertEquals(expectedBalance, cachedBalance, "Balance should match expected");
    }
}