package com.gnilc.novum.withdrawal.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.service.CustomerService;
import com.gnilc.novum.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.novum.finance.entity.enums.LedgerDirection;
import com.gnilc.novum.finance.entity.enums.LedgerType;
import com.gnilc.novum.finance.service.CustomerLedgerService;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class WithdrawalReleaseService {
    private final CustomerService customers;
    private final CustomerLedgerService ledger;
    private final I18nMessageService messages;

    public WithdrawalReleaseService(
            CustomerService customers,
            CustomerLedgerService ledger,
            I18nMessageService messages) {
        this.customers = customers;
        this.ledger = ledger;
        this.messages = messages;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void release(WithdrawalBo withdrawal) {
        CustomerBo customer = customers.getCustomer(
                withdrawal.getCustomerId(), true);
        Preconditions.checkError(customer != null && customer.getBalance() != null,
                messages.get("system.customer.notFound"));
        BigDecimal before = customer.getBalance();
        Preconditions.checkError(customers.increaseBalance(
                        customer.getId(), withdrawal.getAmount()),
                messages.get("system.withdrawal.release.failed"));

        CustomerLedgerBo entry = new CustomerLedgerBo();
        entry.setCustomerId(customer.getId());
        entry.setAmount(withdrawal.getAmount());
        entry.setDirection(LedgerDirection.INCOME);
        entry.setType(LedgerType.WITHDRAWAL_RELEASE);
        entry.setRef(withdrawal.getId().toString());
        entry.setBalanceBefore(before);
        entry.setBalanceAfter(before.add(withdrawal.getAmount()));
        Preconditions.checkError(ledger.append(entry),
                messages.get("system.withdrawal.ledger.append.failed"));
    }
}
