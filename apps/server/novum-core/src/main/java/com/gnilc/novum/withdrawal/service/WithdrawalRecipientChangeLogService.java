package com.gnilc.novum.withdrawal.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.novum.withdrawal.dao.WithdrawalRecipientChangeLogDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalRecipientChangeLogBo;
import org.springframework.stereotype.Service;

@Service
public class WithdrawalRecipientChangeLogService extends ServiceImpl<
        WithdrawalRecipientChangeLogDao,
        WithdrawalRecipientChangeLogBo> {
}
