package com.gnilc.fission.withdrawal.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.fission.withdrawal.dao.WithdrawalRecipientChangeLogDao;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalRecipientChangeLogBo;
import org.springframework.stereotype.Service;

@Service
public class WithdrawalRecipientChangeLogService extends ServiceImpl<
        WithdrawalRecipientChangeLogDao,
        WithdrawalRecipientChangeLogBo> {
}
