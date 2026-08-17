package com.gnilc.novum.payment.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.novum.payment.dao.PaymentTransactionDao;
import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionType;
import com.gnilc.novum.payment.service.PaymentTransactionService;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service("paymentTransactionService")
public class PaymentTransactionServiceImpl
        extends ServiceImpl<PaymentTransactionDao, PaymentTransactionBo>
        implements PaymentTransactionService {
    @Override
    public PaymentTransactionBo getByTransactionNo(
            String transactionNo, boolean lock) {
        if (transactionNo == null) {
            return null;
        }
        return lambdaQuery()
                .eq(PaymentTransactionBo::getTransactionNo, transactionNo)
                .last(lock, " FOR UPDATE")
                .one();
    }

    @Override
    public PaymentTransactionBo getByReference(
            PaymentTransactionType type, Long refId, boolean lock) {
        if (type == null || refId == null) {
            return null;
        }
        return lambdaQuery()
                .eq(PaymentTransactionBo::getType, type)
                .eq(PaymentTransactionBo::getRefId, refId)
                .last(lock, " FOR UPDATE")
                .one();
    }

    @Override
    public List<PaymentTransactionBo> getByReferences(
            PaymentTransactionType type, List<Long> refIds) {
        if (type == null || refIds == null || refIds.isEmpty()) {
            return List.of();
        }
        return lambdaQuery()
                .eq(PaymentTransactionBo::getType, type)
                .in(PaymentTransactionBo::getRefId, refIds)
                .list();
    }

    @Override
    public List<PaymentTransactionBo> getStaleInProgressDeposits(
            Instant createdBefore) {
        if (createdBefore == null) {
            return List.of();
        }
        return lambdaQuery()
                .eq(PaymentTransactionBo::getType,
                        PaymentTransactionType.DEPOSIT)
                .eq(PaymentTransactionBo::getStatus,
                        PaymentTransactionStatus.IN_PROGRESS)
                .lt(PaymentTransactionBo::getCreateTime, createdBefore)
                .orderByAsc(PaymentTransactionBo::getId)
                .list();
    }
}
