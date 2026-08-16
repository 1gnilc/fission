package com.gnilc.novum.deposit.service;

import com.gnilc.novum.deposit.entity.enums.DepositCompletionSource;

import java.math.BigDecimal;
import java.time.Instant;

/** Deposit Completion 结果。 */
public record DepositCompletionResult(
        String txnId,
        BigDecimal credit,
        DepositCompletionSource source,
        Instant completionTime,
        boolean duplicate) {
}
