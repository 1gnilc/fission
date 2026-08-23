package com.gnilc.novum.finance.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.novum.finance.entity.bo.CustomerLedgerBo;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.novum.finance.entity.dto.AdminLedgerPageDto;
import com.gnilc.novum.finance.entity.vo.AdminLedgerVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Customer Balance Ledger 追加与查询持久化。 */
@Mapper
public interface CustomerLedgerDao extends BaseMapper<CustomerLedgerBo> {
    IPage<AdminLedgerVo> selectAdminPage(
            IPage<AdminLedgerVo> page,
            @Param("query") AdminLedgerPageDto query);
}
