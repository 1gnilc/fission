package com.gnilc.novum.payment.callback;

import lombok.Value;

import java.math.BigDecimal;

@Value
public class TransferCallback {
    String transactionNo;
    String providerTransactionNo;
    BigDecimal amount;
    TransferOutcome outcome;
}
