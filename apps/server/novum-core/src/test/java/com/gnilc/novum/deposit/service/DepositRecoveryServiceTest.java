package com.gnilc.novum.deposit.service;

import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DepositRecoveryServiceTest {
    @Test
    void recoveryClosesOnlyCandidatesOlderThanFortyMinutes() {
        PaymentTransactionService transactions = mock(PaymentTransactionService.class);
        DepositPersistenceService persistence = mock(DepositPersistenceService.class);
        Instant cutoff = Instant.parse("2026-08-14T04:20:00Z");
        PaymentTransactionBo stale = new PaymentTransactionBo();
        stale.setTxnId("PT20260814010203004000000");
        when(transactions.getStaleInProgress(cutoff)).thenReturn(List.of(stale));
        DepositRecoveryService recovery = new DepositRecoveryService(
                transactions,
                persistence,
                Clock.fixed(Instant.parse("2026-08-14T05:00:00Z"), ZoneOffset.UTC));

        recovery.recover();

        verify(persistence).closeStale(stale.getTxnId(), cutoff);
    }
}
