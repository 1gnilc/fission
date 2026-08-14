package com.gnilc.novum.deposit.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.novum.deposit.entity.enums.DepositStatus;

/** Deposit 记录持久化服务。 */
public interface DepositRecordService extends IService<DepositBo> {
    DepositBo getByTxnId(String txnId, boolean lock);

    DepositBo getCustomerDeposit(String txnId, Long customerId);

    IPage<DepositBo> getCustomerPage(
            Long customerId,
            DepositStatus status,
            long currentPage,
            long pageSize);
}
