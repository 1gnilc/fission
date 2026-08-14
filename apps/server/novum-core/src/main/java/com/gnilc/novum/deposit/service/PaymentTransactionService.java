package com.gnilc.novum.deposit.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;

import java.util.List;
import java.time.Instant;

/** Payment Transaction 持久化服务。 */
public interface PaymentTransactionService extends IService<PaymentTransactionBo> {
    PaymentTransactionBo getByTxnId(String txnId, boolean lock);

    List<PaymentTransactionBo> getByTxnIds(List<String> txnIds);

    List<PaymentTransactionBo> getStaleInProgress(Instant createdBefore);
}
