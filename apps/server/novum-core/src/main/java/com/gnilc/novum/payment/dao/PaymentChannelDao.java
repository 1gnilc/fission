package com.gnilc.novum.payment.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.payment.entity.bo.PaymentChannelBo;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PaymentChannelDao extends BaseMapper<PaymentChannelBo> {
}
