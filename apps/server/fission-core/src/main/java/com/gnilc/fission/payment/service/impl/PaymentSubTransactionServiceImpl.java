package com.gnilc.fission.payment.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gnilc.fission.payment.dao.PaymentSubTransactionDao;
import com.gnilc.fission.payment.entity.bo.PaymentSubTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import com.gnilc.fission.payment.service.PaymentSubTransactionService;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

/** 提供已接受支付结果的插入和身份查询；幂等及状态决策由持有父交易锁的应用流程负责。 */
@Service
public class PaymentSubTransactionServiceImpl
        implements PaymentSubTransactionService {
    private final PaymentSubTransactionDao paymentSubTransactionDao;

    public PaymentSubTransactionServiceImpl(
            PaymentSubTransactionDao paymentSubTransactionDao) {
        this.paymentSubTransactionDao = paymentSubTransactionDao;
    }

    @Override
    public boolean insert(PaymentSubTransactionBo subTransaction) {
        return subTransaction != null
                && subTransaction.getId() == null
                && paymentSubTransactionDao.insert(subTransaction) == 1;
    }

    /** 查询父交易下的 INITIAL 证据；并发应用结果的调用方需先持有父交易锁。 */
    @Override
    public PaymentSubTransactionBo getInitial(String transactionNo) {
        if (transactionNo == null) {
            return null;
        }
        return paymentSubTransactionDao.selectOne(
                Wrappers.<PaymentSubTransactionBo>lambdaQuery()
                .eq(PaymentSubTransactionBo::getTransactionNo, transactionNo)
                .eq(PaymentSubTransactionBo::getPaymentType,
                        PaymentSubTransactionType.INITIAL));
    }

    /** 按父交易与 Provider 付款编号读取既有证据，不能只用父交易号区分多笔追加付款。 */
    @Override
    public PaymentSubTransactionBo getByPaymentNo(
            String transactionNo, String paymentNo) {
        if (transactionNo == null || paymentNo == null) {
            return null;
        }
        return paymentSubTransactionDao.selectOne(
                Wrappers.<PaymentSubTransactionBo>lambdaQuery()
                .eq(PaymentSubTransactionBo::getTransactionNo, transactionNo)
                .eq(PaymentSubTransactionBo::getPaymentNo, paymentNo));
    }

    @Override
    public PaymentSubTransactionBo getFinalTransfer(String transactionNo) {
        if (transactionNo == null) {
            return null;
        }
        return paymentSubTransactionDao.selectOne(
                Wrappers.<PaymentSubTransactionBo>lambdaQuery()
                .eq(PaymentSubTransactionBo::getTransactionNo, transactionNo)
                .isNull(PaymentSubTransactionBo::getPaymentType));
    }

    @Override
    public List<PaymentSubTransactionBo> getByIds(Collection<Long> ids) {
        return ids == null || ids.isEmpty()
                ? List.of()
                : paymentSubTransactionDao.selectByIds(ids);
    }
}
