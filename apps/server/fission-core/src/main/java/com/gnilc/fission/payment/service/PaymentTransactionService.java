package com.gnilc.fission.payment.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.dto.PaymentTransactionPageDto;
import com.gnilc.fission.payment.entity.vo.PaymentTransactionDataVo;
import com.gnilc.fission.payment.entity.vo.PaymentTransactionVo;
import com.gnilc.fission.payment.strategy.initiation.PaymentInitiationRecorder;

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

    PageResult<PaymentTransactionVo> getPage(PaymentTransactionPageDto dto);

    PaymentTransactionDataVo getData(Long id);
}
