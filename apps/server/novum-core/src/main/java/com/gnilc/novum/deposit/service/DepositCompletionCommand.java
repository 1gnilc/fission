package com.gnilc.novum.deposit.service;

import com.gnilc.novum.payment.entity.enums.PaymentCompletionSource;

import java.math.BigDecimal;

/** Deposit Completion 的最小权威输入。 */
public record DepositCompletionCommand(
        String transactionNo,
        BigDecimal amount,
        PaymentCompletionSource source,
        Long adminId,
        String reason) {
}
