package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;

/** 管理员最终终止等待重试的提现并释放资金时提供的原因。 */
@Data
public class WithdrawalTerminationDto {
    /** 必填原因，最多五百个 Unicode 码点，不允许首尾空白。 */
    private String reason;
}
