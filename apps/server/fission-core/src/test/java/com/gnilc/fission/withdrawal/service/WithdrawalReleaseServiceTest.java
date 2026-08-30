package com.gnilc.fission.withdrawal.service;

import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class WithdrawalReleaseServiceTest {
    @Test
    void releaseRequestsOneMovementForTheCompleteWithdrawalHold() {
        CustomerBalanceMovementService movements =
                mock(CustomerBalanceMovementService.class);
        WithdrawalReleaseService releases = new WithdrawalReleaseService(movements);
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setId(41L);
        withdrawal.setCustomerId(84L);
        withdrawal.setAmount(new BigDecimal("100.000000"));

        releases.release(withdrawal);

        verify(movements).apply(
                84L,
                LedgerType.WITHDRAWAL_RELEASE,
                new BigDecimal("100.000000"),
                "41");
    }
}
