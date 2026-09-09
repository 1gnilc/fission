package com.gnilc.fission.withdrawal.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalQueryDto;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalDetailVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;

import java.time.Instant;

/** Withdrawal 持久化。 */
@Mapper
public interface WithdrawalDao extends BaseMapper<WithdrawalBo> {
    IPage<WithdrawalVo> selectWithdrawalPage(
            IPage<WithdrawalVo> page,
            @Param("query") WithdrawalQueryDto query);

    WithdrawalDetailVo selectWithdrawalDetail(@Param("id") Long id);

    WithdrawalBo selectByIdForUpdate(@Param("id") Long id);

    int transitionStatus(
            @Param("id") Long id,
            @Param("expectedStatus") WithdrawalStatus expectedStatus,
            @Param("targetStatus") WithdrawalStatus targetStatus,
            @Param("reviewTime") Instant reviewTime,
            @Param("paidTime") Instant paidTime,
            @Param("rejectionReason") String rejectionReason);

    int updateRemark(@Param("id") Long id, @Param("remark") String remark);

    int terminate(
            @Param("id") Long id,
            @Param("terminationReason") String terminationReason);

}
