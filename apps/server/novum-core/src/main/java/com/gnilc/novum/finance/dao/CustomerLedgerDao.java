package com.gnilc.novum.finance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.finance.entity.bo.CustomerLedgerBo;
import org.apache.ibatis.annotations.Mapper;

/** Customer Ledger 追加与查询持久化。 */
@Mapper
public interface CustomerLedgerDao extends BaseMapper<CustomerLedgerBo> {
}
