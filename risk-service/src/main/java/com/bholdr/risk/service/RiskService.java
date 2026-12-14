package com.bholdr.risk.service;

import com.bholdr.shared.events.RiskCheckCommand;
import com.bholdr.shared.events.RiskCheckReply;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class RiskService {

    public RiskCheckReply checkRisk(RiskCheckCommand command) {
        UUID fromWalletId = command.getFromWalletId();
        UUID toWalletId = command.getToWalletId();
        Long amountMinor = command.getAmountMinor();
        String currency = command.getCurrency();

        // Simple fraud rule: reject transfers to blacklisted accounts
        // In a real system, this would check against known fraud patterns
        boolean isFraudulent = isKnownFraudulentAccount(toWalletId);

        // Velocity check: daily limit (example: 100,000 paise = 1000 INR per day per wallet)
        // For now, we'll just check a simple cap
        boolean exceedsDailyLimit = amountMinor > 50000L; // 500 INR daily cap

        if (isFraudulent || exceedsDailyLimit) {
            String reason = isFraudulent ? "FRAUDULENT_ACCOUNT" : "DAILY_VELOCITY_LIMIT_EXCEEDED";
            return new RiskCheckReply(command.getTransferId(), false, reason);
        }

        return new RiskCheckReply(command.getTransferId(), true, null);
    }

    private boolean isKnownFraudulentAccount(UUID walletId) {
        // Placeholder: in real system, check against fraud database
        return false;
    }
}