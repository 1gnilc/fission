package com.gnilc.novum.deposit.service;

import com.gnilc.novum.payment.entity.enums.PaymentCompletionSource;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;

/** Deposit Completion 结果。 */
@Value
public class DepositCompletionResult {
    String transactionNo;
    BigDecimal credit;
    PaymentCompletionSource source;
    Instant completionTime;
    boolean duplicate;
}
