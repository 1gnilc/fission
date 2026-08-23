package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerLedgerService;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class WithdrawalReleaseService {
    private final CustomerService customerService;
    private final CustomerLedgerService customerLedgerService;
    private final I18nMessageService i18nMessageService;

    public WithdrawalReleaseService(
            CustomerService customerService,
            CustomerLedgerService customerLedgerService,
            I18nMessageService i18nMessageService) {
        this.customerService = customerService;
        this.customerLedgerService = customerLedgerService;
        this.i18nMessageService = i18nMessageService;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void release(WithdrawalBo withdrawal) {
        CustomerBo customer = customerService.getCustomer(
                withdrawal.getCustomerId(), true);
        Preconditions.checkError(customer != null && customer.getBalance() != null,
                i18nMessageService.get("system.customer.notFound"));
        BigDecimal before = customer.getBalance();
        Preconditions.checkError(customerService.increaseBalance(
                        customer.getId(), withdrawal.getAmount()),
                i18nMessageService.get("system.withdrawal.release.failed"));

        CustomerLedgerBo entry = new CustomerLedgerBo();
        entry.setCustomerId(customer.getId());
        entry.setAmount(withdrawal.getAmount());
        entry.setDirection(LedgerDirection.INCOME);
        entry.setType(LedgerType.WITHDRAWAL_RELEASE);
        entry.setRef(withdrawal.getId().toString());
        entry.setBalanceBefore(before);
        entry.setBalanceAfter(before.add(withdrawal.getAmount()));
        Preconditions.checkError(customerLedgerService.append(entry),
                i18nMessageService.get("system.withdrawal.ledger.append.failed"));
    }
}
