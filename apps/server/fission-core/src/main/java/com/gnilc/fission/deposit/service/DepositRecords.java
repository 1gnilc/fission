package com.gnilc.fission.deposit.service;

import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import lombok.Value;

/** 一对一 Deposit 与 Payment Transaction。 */
@Value
public class DepositRecords {
    DepositBo deposit;
    PaymentTransactionBo transaction;
}
