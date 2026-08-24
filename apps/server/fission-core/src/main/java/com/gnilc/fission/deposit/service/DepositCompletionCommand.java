package com.gnilc.fission.deposit.service;

import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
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
