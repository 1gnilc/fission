package com.gnilc.novum.deposit.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import org.apache.ibatis.annotations.Mapper;

/** Payment Transaction 持久化。 */
@Mapper
public interface PaymentTransactionDao extends BaseMapper<PaymentTransactionBo> {
}
