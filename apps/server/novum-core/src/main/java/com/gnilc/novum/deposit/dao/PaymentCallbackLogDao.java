package com.gnilc.novum.deposit.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.deposit.entity.bo.PaymentCallbackLogBo;
import org.apache.ibatis.annotations.Mapper;

/** Payment Callback Log 追加与查询持久化。 */
@Mapper
public interface PaymentCallbackLogDao extends BaseMapper<PaymentCallbackLogBo> {
}
