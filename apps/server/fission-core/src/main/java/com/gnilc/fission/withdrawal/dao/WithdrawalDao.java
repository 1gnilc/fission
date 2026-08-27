package com.gnilc.fission.withdrawal.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.fission.withdrawal.entity.dto.AdminWithdrawalPageDto;
import com.gnilc.fission.withdrawal.entity.vo.AdminWithdrawalDetailVo;
import com.gnilc.fission.withdrawal.entity.vo.AdminWithdrawalVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;

import java.time.Instant;

/** Withdrawal 持久化。 */
@Mapper
public interface WithdrawalDao extends BaseMapper<WithdrawalBo> {
    IPage<AdminWithdrawalVo> selectAdminPage(
            IPage<AdminWithdrawalVo> page,
            @Param("query") AdminWithdrawalPageDto query);

    AdminWithdrawalDetailVo selectAdminDetail(@Param("id") Long id);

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

    int updateRecipient(
            @Param("id") Long id,
            @Param("paymentBankId") Long paymentBankId,
            @Param("bankName") String bankName,
            @Param("accountHolder") String accountHolder,
            @Param("accountNumber") String accountNumber);
}
