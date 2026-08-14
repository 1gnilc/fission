package com.gnilc.novum.deposit.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.deposit.entity.bo.DepositAmountOptionBo;
import org.apache.ibatis.annotations.Mapper;

/** Deposit Amount Option 持久化。 */
@Mapper
public interface DepositAmountOptionDao extends BaseMapper<DepositAmountOptionBo> {
}
