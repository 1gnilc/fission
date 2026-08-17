package com.gnilc.novum.deposit.service;

import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;

/** 一对一 Deposit 与 Payment Transaction。 */
public record DepositRecords(DepositBo deposit, PaymentTransactionBo transaction) {
}
