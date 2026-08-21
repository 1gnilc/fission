package com.gnilc.novum.deposit.service;

import com.gnilc.novum.payment.entity.enums.PaymentCompletionSource;
import lombok.Value;

import java.math.BigDecimal;

/** Deposit Completion 的最小权威输入。 */
@Value
public class DepositCompletionCommand {
    String transactionNo;
    BigDecimal amount;
    PaymentCompletionSource source;
    Long adminId;
    String reason;
}
