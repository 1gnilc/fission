package com.gnilc.novum.withdrawal.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalAmountOptionBo;
import org.apache.ibatis.annotations.Mapper;

/** Withdrawal Amount Option 持久化。 */
@Mapper
public interface WithdrawalAmountOptionDao extends BaseMapper<WithdrawalAmountOptionBo> {
}
