package com.gnilc.fission.withdrawal.service;

import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WithdrawalReleaseService {
    private final CustomerBalanceMovementService customerBalanceMovementService;

    public WithdrawalReleaseService(CustomerBalanceMovementService customerBalanceMovementService) {
        this.customerBalanceMovementService = customerBalanceMovementService;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void release(WithdrawalBo withdrawal) {
        customerBalanceMovementService.apply(
                withdrawal.getCustomerId(),
                LedgerType.WITHDRAWAL_RELEASE,
                withdrawal.getAmount(),
                withdrawal.getId().toString());
    }
}
