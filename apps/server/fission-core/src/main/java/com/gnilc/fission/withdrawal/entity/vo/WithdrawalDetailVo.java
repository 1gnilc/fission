package com.gnilc.fission.withdrawal.entity.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/** Withdrawal 详情与 Transfer Attempt History。 */
@EqualsAndHashCode(callSuper = true)
@Data
public class WithdrawalDetailVo extends WithdrawalVo {
    private List<TransferAttemptVo> transferAttempts;
}
