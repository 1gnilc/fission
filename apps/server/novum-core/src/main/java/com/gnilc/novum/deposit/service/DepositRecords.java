package com.gnilc.novum.deposit.service;

import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import lombok.Value;

/** 一对一 Deposit 与 Payment Transaction。 */
@Value
public class DepositRecords {
    DepositBo deposit;
    PaymentTransactionBo transaction;
}
