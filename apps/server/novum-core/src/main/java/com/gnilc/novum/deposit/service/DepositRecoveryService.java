package com.gnilc.novum.deposit.service;

import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.service.PaymentTransactionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** 关闭超过发起等待窗口的 Deposit 精确状态对。 */
@Service
public class DepositRecoveryService {
    private static final Duration STALE_AGE = Duration.ofMinutes(40);

    private final PaymentTransactionService transactions;
    private final DepositPersistenceService persistence;
    private final Clock clock;

    public DepositRecoveryService(
            PaymentTransactionService transactions,
            DepositPersistenceService persistence,
            Clock clock) {
        this.transactions = transactions;
        this.persistence = persistence;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "PT2H", initialDelayString = "PT2H")
    public void recover() {
        Instant cutoff = clock.instant().minus(STALE_AGE);
        for (PaymentTransactionBo transaction
                : transactions.getStaleInProgressDeposits(cutoff)) {
            persistence.closeStale(transaction.getTransactionNo(), cutoff);
        }
    }
}
