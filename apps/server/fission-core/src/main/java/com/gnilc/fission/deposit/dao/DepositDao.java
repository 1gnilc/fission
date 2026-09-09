package com.gnilc.fission.deposit.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.fission.deposit.entity.dto.DepositQueryDto;
import com.gnilc.fission.deposit.entity.vo.DepositDetailVo;
import com.gnilc.fission.deposit.entity.vo.DepositVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Deposit 持久化。 */
@Mapper
public interface DepositDao extends BaseMapper<DepositBo> {
    IPage<DepositVo> selectDepositPage(
            IPage<DepositVo> page,
            @Param("query") DepositQueryDto query);

    DepositDetailVo selectDepositDetail(
            @Param("transactionNo") String transactionNo);
}
