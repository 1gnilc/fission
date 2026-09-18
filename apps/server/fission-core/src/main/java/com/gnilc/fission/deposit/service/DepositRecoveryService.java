package com.gnilc.fission.deposit.service;

import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** 关闭超过发起等待窗口的 Deposit 精确状态对。 */
@Service
public class DepositRecoveryService {
    private static final Duration STALE_AGE = Duration.ofMinutes(40);

    private final PaymentTransactionService paymentTransactionService;
    private final DepositPersistenceService depositPersistenceService;
    private final Clock clock;

    public DepositRecoveryService(
            PaymentTransactionService paymentTransactionService,
            DepositPersistenceService depositPersistenceService,
            Clock clock) {
        this.paymentTransactionService = paymentTransactionService;
        this.depositPersistenceService = depositPersistenceService;
        this.clock = clock;
    }

    /**
     * 每轮处理创建时间早于当前时点四十分钟的待处理充值候选。
     * <p>调度间隔为两小时，不保证在第四十分钟立即关闭；实际关闭资格由短事务重新检查。</p>
     */
    @Scheduled(fixedDelayString = "PT2H", initialDelayString = "PT2H")
    public void recover() {
        Instant cutoff = clock.instant().minus(STALE_AGE);
        for (PaymentTransactionBo transaction
                : paymentTransactionService.getStaleInProgressDeposits(cutoff)) {
            depositPersistenceService.closeStale(transaction.getTransactionNo(), cutoff);
        }
    }
}
