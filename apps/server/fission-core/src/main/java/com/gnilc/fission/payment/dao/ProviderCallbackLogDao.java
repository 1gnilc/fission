package com.gnilc.fission.payment.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.payment.entity.bo.ProviderCallbackLogBo;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ProviderCallbackLogDao extends BaseMapper<ProviderCallbackLogBo> {
}
