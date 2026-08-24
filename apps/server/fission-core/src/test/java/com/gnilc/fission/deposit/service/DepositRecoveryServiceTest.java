package com.gnilc.fission.deposit.service;

import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DepositRecoveryServiceTest {
    @Test
    void recoversOnlyTransactionsReturnedByTheDepositScopedQuery() {
        Instant now = Instant.parse("2026-08-18T04:00:00Z");
        Instant cutoff = now.minus(Duration.ofMinutes(40));
        PaymentTransactionBo deposit = new PaymentTransactionBo();
        deposit.setTransactionNo("PT20260818030000000000000");
        PaymentTransactionService transactions =
                mock(PaymentTransactionService.class);
        DepositPersistenceService persistence =
                mock(DepositPersistenceService.class);
        when(transactions.getStaleInProgressDeposits(cutoff))
                .thenReturn(List.of(deposit));
        DepositRecoveryService recovery = new DepositRecoveryService(
                transactions,
                persistence,
                Clock.fixed(now, ZoneOffset.UTC));

        recovery.recover();

        verify(transactions).getStaleInProgressDeposits(cutoff);
        verify(persistence).closeStale(deposit.getTransactionNo(), cutoff);
    }
}
