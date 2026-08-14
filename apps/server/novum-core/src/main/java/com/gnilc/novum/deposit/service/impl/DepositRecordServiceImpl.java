package com.gnilc.novum.deposit.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.novum.deposit.dao.DepositDao;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.novum.deposit.entity.enums.DepositStatus;
import com.gnilc.novum.deposit.service.DepositRecordService;
import org.springframework.stereotype.Service;

/** Deposit 记录持久化服务实现。 */
@Service
public class DepositRecordServiceImpl extends ServiceImpl<DepositDao, DepositBo>
        implements DepositRecordService {
    @Override
    public DepositBo getByTxnId(String txnId, boolean lock) {
        if (txnId == null) {
            return null;
        }
        return lambdaQuery()
                .eq(DepositBo::getTxnId, txnId)
                .last(lock, " FOR UPDATE")
                .one();
    }

    @Override
    public DepositBo getCustomerDeposit(String txnId, Long customerId) {
        if (txnId == null || customerId == null) {
            return null;
        }
        return lambdaQuery()
                .eq(DepositBo::getTxnId, txnId)
                .eq(DepositBo::getCustomerId, customerId)
                .one();
    }

    @Override
    public IPage<DepositBo> getCustomerPage(
            Long customerId,
            DepositStatus status,
            long currentPage,
            long pageSize) {
        return lambdaQuery()
                .eq(DepositBo::getCustomerId, customerId)
                .eq(status != null, DepositBo::getStatus, status)
                .orderByDesc(DepositBo::getCreateTime)
                .orderByDesc(DepositBo::getId)
                .page(new Page<>(currentPage, pageSize));
    }
}
