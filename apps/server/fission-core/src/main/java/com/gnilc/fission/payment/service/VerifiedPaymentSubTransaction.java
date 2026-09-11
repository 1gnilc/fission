package com.gnilc.fission.payment.service;

import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import lombok.Value;

import java.math.BigDecimal;

/** Verified Provider or Admin facts accepted by the application seam. */
@Value
public class VerifiedPaymentSubTransaction {
    PaymentOperation operation;
    String transactionNo;
    PaymentSubTransactionType paymentType;
    PaymentSubTransactionOutcome outcome;
    String providerTransactionNo;
    String paymentNo;
    BigDecimal providerAmount;
    PaymentCompletionSource source;
    Long adminId;
    String reason;
}
