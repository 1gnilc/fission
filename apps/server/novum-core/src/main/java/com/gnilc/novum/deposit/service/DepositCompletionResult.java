package com.gnilc.novum.deposit.service;

import com.gnilc.novum.payment.entity.enums.PaymentCompletionSource;

import java.math.BigDecimal;
import java.time.Instant;

/** Deposit Completion 结果。 */
public record DepositCompletionResult(
        String transactionNo,
        BigDecimal credit,
        PaymentCompletionSource source,
        Instant completionTime,
        boolean duplicate) {
}
