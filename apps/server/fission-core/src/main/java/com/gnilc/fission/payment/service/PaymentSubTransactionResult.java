package com.gnilc.fission.payment.service;

import lombok.Value;

/** Application classification and authoritative Sub-Transaction identity. */
@Value
public class PaymentSubTransactionResult {
    PaymentSubTransactionStatus status;
    Long subTransactionId;
}
