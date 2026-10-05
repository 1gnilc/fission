package com.gnilc.fission.compute.dao;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.fission.compute.entity.bo.ComputeWalletRecordBo;
import com.gnilc.fission.compute.entity.dto.AdminComputeWalletPageDto;
import com.gnilc.fission.compute.entity.vo.ComputeWalletRecordVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
@Mapper
public interface ComputeWalletDao extends BaseMapper<ComputeWalletRecordBo> {
    int updateWallet(@Param("customerId") Long customerId, @Param("balance") BigDecimal balance,
                     @Param("earned") BigDecimal earned);
    Instant firstFunding(@Param("customerId") Long customerId);
    LocalDate lastSettlement(@Param("customerId") Long customerId);
    BigDecimal settlementBalance(@Param("customerId") Long customerId,
                                @Param("date") LocalDate date, @Param("midnight") Instant midnight);
    List<Long> dueCustomers(@Param("afterId") long afterId, @Param("date") LocalDate date,
                           @Param("midnight") Instant midnight);
    IPage<ComputeWalletRecordVo> adminPage(IPage<ComputeWalletRecordVo> page,
                                         @Param("query") AdminComputeWalletPageDto query);
}
