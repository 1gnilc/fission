package com.gnilc.novum.deposit.service;

import com.gnilc.novum.deposit.entity.enums.DepositCompletionSource;
import com.gnilc.novum.deposit.entity.bo.PaymentCallbackLogBo;

import java.math.BigDecimal;

/** Deposit Completion 的最小权威输入。 */
public record DepositCompletionCommand(
        String txnId,
        BigDecimal amount,
        DepositCompletionSource source,
        String reason,
        PaymentCallbackLogBo callbackLog) {
    public DepositCompletionCommand(
            String txnId,
            BigDecimal amount,
            DepositCompletionSource source,
            String reason) {
        this(txnId, amount, source, reason, null);
    }
}
