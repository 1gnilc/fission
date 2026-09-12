package com.gnilc.fission.withdrawal.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.time.Instant;

/** Withdrawal 持久化服务。 */
@Service
public class WithdrawalRecordService extends ServiceImpl<WithdrawalDao, WithdrawalBo> {
    public long countDailyApplications(Long customerId, Instant from, Instant to) {
        return lambdaQuery()
                .eq(WithdrawalBo::getCustomerId, customerId)
                .ge(WithdrawalBo::getCreateTime, from)
                .lt(WithdrawalBo::getCreateTime, to)
                .notIn(WithdrawalBo::getStatus, WithdrawalStatus.REJECTED, WithdrawalStatus.TRANSFER_FAILED)
                .count();
    }

    public long countByStatuses(Set<WithdrawalStatus> statuses) {
        return lambdaQuery()
                .in(WithdrawalBo::getStatus, statuses)
                .count();
    }
}
