package com.gnilc.novum.deposit.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.deposit.entity.bo.DepositChannelBo;
import org.apache.ibatis.annotations.Mapper;

/** Deposit Channel 持久化。 */
@Mapper
public interface DepositChannelDao extends BaseMapper<DepositChannelBo> {
}
