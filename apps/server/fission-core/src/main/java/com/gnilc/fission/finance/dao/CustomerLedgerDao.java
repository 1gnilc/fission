package com.gnilc.fission.finance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.fission.finance.entity.dto.CustomerLedgerQueryDto;
import com.gnilc.fission.finance.entity.vo.CustomerLedgerVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Customer Balance Ledger 追加与查询持久化。 */
@Mapper
public interface CustomerLedgerDao extends BaseMapper<CustomerLedgerBo> {
    IPage<CustomerLedgerVo> selectLedgerPage(
            IPage<CustomerLedgerVo> page,
            @Param("query") CustomerLedgerQueryDto query);
}
