package com.gnilc.fission.payment.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PaymentChannelDao extends BaseMapper<PaymentChannelBo> {
}
