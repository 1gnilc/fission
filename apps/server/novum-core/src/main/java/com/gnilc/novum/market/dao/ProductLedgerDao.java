package com.gnilc.novum.market.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.market.entity.bo.ProductLedgerBo;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ProductLedgerDao extends BaseMapper<ProductLedgerBo> {
}
