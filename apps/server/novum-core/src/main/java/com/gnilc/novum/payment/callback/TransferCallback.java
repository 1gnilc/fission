package com.gnilc.novum.payment.callback;

import java.math.BigDecimal;

public record TransferCallback(
        String transactionNo,
        String providerTransactionNo,
        BigDecimal amount,
        TransferOutcome outcome) {
}
