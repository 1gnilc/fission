package com.gnilc.novum.payment.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionType;

import java.time.Instant;
import java.util.List;

public interface PaymentTransactionService extends IService<PaymentTransactionBo> {
    PaymentTransactionBo getByTransactionNo(String transactionNo, boolean lock);

    PaymentTransactionBo getByReference(
            PaymentTransactionType type, Long refId, boolean lock);

    List<PaymentTransactionBo> getByReferences(
            PaymentTransactionType type, List<Long> refIds);

    List<PaymentTransactionBo> getStaleInProgressDeposits(Instant createdBefore);
}
