package com.gnilc.novum.payment.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.payment.entity.bo.ProviderCallbackLogBo;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ProviderCallbackLogDao extends BaseMapper<ProviderCallbackLogBo> {
}
