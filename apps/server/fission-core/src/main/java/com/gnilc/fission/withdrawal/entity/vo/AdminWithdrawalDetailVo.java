package com.gnilc.fission.withdrawal.entity.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/** Admin Withdrawal 只读详情。 */
@EqualsAndHashCode(callSuper = true)
@Data
public class AdminWithdrawalDetailVo extends AdminWithdrawalVo {
    private List<TransferAttemptVo> transferAttempts;
}
