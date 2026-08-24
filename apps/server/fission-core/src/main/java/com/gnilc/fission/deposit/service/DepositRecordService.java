package com.gnilc.fission.deposit.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;

/** Deposit 记录持久化服务。 */
public interface DepositRecordService extends IService<DepositBo> {
    DepositBo getById(Long id, boolean lock);

    DepositBo getCustomerDeposit(Long id, Long customerId);

    IPage<DepositBo> getCustomerPage(
            Long customerId,
            DepositStatus status,
            long currentPage,
            long pageSize);
}
