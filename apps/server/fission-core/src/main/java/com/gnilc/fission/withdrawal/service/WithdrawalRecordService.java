package com.gnilc.fission.withdrawal.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import org.springframework.stereotype.Service;

/** Withdrawal 持久化服务。 */
@Service
public class WithdrawalRecordService extends ServiceImpl<WithdrawalDao, WithdrawalBo> {
}
