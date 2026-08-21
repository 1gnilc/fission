package com.gnilc.novum.payment.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.entity.vo.PaymentTransactionDataVo;
import com.gnilc.novum.payment.strategy.PaymentInitiationRecorder;

import java.time.Instant;
import java.util.List;

public interface PaymentTransactionService
        extends IService<PaymentTransactionBo>, PaymentInitiationRecorder {
    PaymentTransactionBo getByTransactionNo(String transactionNo, boolean lock);

    PaymentTransactionBo getUniqueCollection(Long depositId, boolean lock);

    List<PaymentTransactionBo> getCollectionsByDepositIds(List<Long> depositIds);

    PaymentTransactionBo getActiveTransfer(Long withdrawalId, boolean lock);

    PaymentTransactionBo getLatestTransfer(Long withdrawalId, boolean lock);

    List<PaymentTransactionBo> getTransferHistory(Long withdrawalId);

    List<PaymentTransactionBo> getTransfersByWithdrawalIds(List<Long> withdrawalIds);

    List<PaymentTransactionBo> getStaleInProgressDeposits(Instant createdBefore);

    PaymentTransactionDataVo getData(Long id);
}
