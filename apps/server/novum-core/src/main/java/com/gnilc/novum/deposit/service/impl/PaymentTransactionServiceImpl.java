package com.gnilc.novum.deposit.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.novum.deposit.dao.PaymentTransactionDao;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.deposit.service.PaymentTransactionService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.time.Instant;
import com.gnilc.novum.deposit.entity.enums.PaymentTransactionStatus;

/** Payment Transaction 持久化服务实现。 */
@Service
public class PaymentTransactionServiceImpl
        extends ServiceImpl<PaymentTransactionDao, PaymentTransactionBo>
        implements PaymentTransactionService {
    @Override
    public PaymentTransactionBo getByTxnId(String txnId, boolean lock) {
        if (txnId == null) {
            return null;
        }
        return lambdaQuery()
                .eq(PaymentTransactionBo::getTxnId, txnId)
                .last(lock, " FOR UPDATE")
                .one();
    }

    @Override
    public List<PaymentTransactionBo> getByTxnIds(List<String> txnIds) {
        if (txnIds == null || txnIds.isEmpty()) {
            return List.of();
        }
        return lambdaQuery()
                .in(PaymentTransactionBo::getTxnId, txnIds)
                .list();
    }

    @Override
    public List<PaymentTransactionBo> getStaleInProgress(Instant createdBefore) {
        if (createdBefore == null) {
            return List.of();
        }
        return lambdaQuery()
                .eq(PaymentTransactionBo::getStatus, PaymentTransactionStatus.IN_PROGRESS)
                .lt(PaymentTransactionBo::getCreateTime, createdBefore)
                .orderByAsc(PaymentTransactionBo::getId)
                .list();
    }
}
