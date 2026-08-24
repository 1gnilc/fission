package com.gnilc.fission.deposit.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.fission.deposit.dao.DepositDao;
import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.deposit.service.DepositRecordService;
import org.springframework.stereotype.Service;

/** Deposit 记录持久化服务实现。 */
@Service
public class DepositRecordServiceImpl extends ServiceImpl<DepositDao, DepositBo>
        implements DepositRecordService {
    @Override
    public DepositBo getById(Long id, boolean lock) {
        if (id == null) {
            return null;
        }
        return lambdaQuery()
                .eq(DepositBo::getId, id)
                .last(lock, " FOR UPDATE")
                .one();
    }

    @Override
    public DepositBo getCustomerDeposit(Long id, Long customerId) {
        if (id == null || customerId == null) {
            return null;
        }
        return lambdaQuery()
                .eq(DepositBo::getId, id)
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
