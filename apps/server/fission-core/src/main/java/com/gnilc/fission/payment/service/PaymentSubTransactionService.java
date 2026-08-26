package com.gnilc.fission.payment.service;

import com.gnilc.fission.payment.entity.bo.PaymentSubTransactionBo;

import java.util.Collection;
import java.util.List;

public interface PaymentSubTransactionService {
    boolean insert(PaymentSubTransactionBo subTransaction);

    PaymentSubTransactionBo getInitial(String transactionNo);

    PaymentSubTransactionBo getByPaymentNo(
            String transactionNo, String paymentNo);

    PaymentSubTransactionBo getFinalTransfer(String transactionNo);

    List<PaymentSubTransactionBo> getByIds(Collection<Long> ids);
}
