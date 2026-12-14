package com.bholdr.wallet.service;

import com.bholdr.wallet.entity.LedgerEntry;
import com.bholdr.wallet.repository.LedgerEntryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j2.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReconciliationService {

    private final LedgerEntryRepository ledgerEntryRepository;

    @Scheduled(fixedDelayString = "${reconciliation.job-interval-ms:60000}")
    @Transactional
    public void reconcileWallets() {
        List<LedgerEntry> allEntries = ledgerEntryRepository.findAll();

        // Group by wallet_id
        // Calculate actual balance from ledger
        // Compare with balance_cached
        // Report mismatches

        // Simple reconciliation: sum up debits and credits per wallet
        // This is a placeholder - full impl would group by wallet
        long totalDebit = allEntries.stream()
                .filter(e -> e.getDirection().name().equals("DEBIT"))
                .mapToLong(LedgerEntry::getAmountMinor)
                .sum();

        long totalCredit = allEntries.stream()
                .filter(e -> e.getDirection().name().equals("CREDIT"))
                .mapToLong(LedgerEntry::getAmountMinor)
                .sum();

        log.info("Reconciliation check: total debits={}, total credits={}", totalDebit, totalCredit);

        // In a full implementation, we'd check each wallet's cached balance
        // against the sum of its ledger entries, and verify
        // that total debits across all transfers equals total credits
    }

    @Transactional
    public void checkWalletBalance(UUID walletId) {
        // Get cached balance
        // Calculate from ledger entries
        // Report mismatch if different

        // Placeholder implementation
        log.info("Checking reconciliation for wallet: {}", walletId);
    }
}