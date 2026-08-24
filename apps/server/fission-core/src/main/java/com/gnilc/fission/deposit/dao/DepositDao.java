package com.gnilc.fission.deposit.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.fission.deposit.entity.dto.AdminDepositPageDto;
import com.gnilc.fission.deposit.entity.vo.AdminDepositDetailVo;
import com.gnilc.fission.deposit.entity.vo.AdminDepositVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Deposit 持久化。 */
@Mapper
public interface DepositDao extends BaseMapper<DepositBo> {
    IPage<AdminDepositVo> selectAdminPage(
            IPage<AdminDepositVo> page,
            @Param("query") AdminDepositPageDto query);

    AdminDepositDetailVo selectAdminDetail(
            @Param("transactionNo") String transactionNo);
}
