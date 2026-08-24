package com.gnilc.fission.withdrawal.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAccountBo;
import org.apache.ibatis.annotations.Mapper;

/** Withdrawal Account 持久化。 */
@Mapper
public interface WithdrawalAccountDao extends BaseMapper<WithdrawalAccountBo> {
}
