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
        CustomerBalanceMovementService customerBalanceMovementService =
                mock(CustomerBalanceMovementService.class);
        WithdrawalReleaseService withdrawalReleaseService = new WithdrawalReleaseService(customerBalanceMovementService);
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setId(41L);
        withdrawal.setCustomerId(84L);
        withdrawal.setAmount(new BigDecimal("100.000000"));

        withdrawalReleaseService.release(withdrawal);

        verify(customerBalanceMovementService).apply(
                84L,
                LedgerType.WITHDRAWAL_RELEASE,
                new BigDecimal("100.000000"),
                "41");
    }
}
