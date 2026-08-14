package com.gnilc.novum.withdrawal.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBankBo;
import org.apache.ibatis.annotations.Mapper;

/** Withdrawal Bank 持久化。 */
@Mapper
public interface WithdrawalBankDao extends BaseMapper<WithdrawalBankBo> {
}
