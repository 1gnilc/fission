package com.gnilc.fission.withdrawal.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalRecipientChangeLogBo;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface WithdrawalRecipientChangeLogDao
        extends BaseMapper<WithdrawalRecipientChangeLogBo> {
}
