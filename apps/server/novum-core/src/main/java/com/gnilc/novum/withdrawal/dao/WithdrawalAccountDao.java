package com.gnilc.novum.withdrawal.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalAccountBo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Withdrawal Account 持久化。 */
@Mapper
public interface WithdrawalAccountDao extends BaseMapper<WithdrawalAccountBo> {
    long countByBankCode(@Param("bankCode") String bankCode);
}
