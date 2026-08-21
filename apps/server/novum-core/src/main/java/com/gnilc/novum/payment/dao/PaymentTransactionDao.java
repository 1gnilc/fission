package com.gnilc.novum.payment.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.payment.entity.bo.PaymentTransactionBo;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PaymentTransactionDao extends BaseMapper<PaymentTransactionBo> {
}
