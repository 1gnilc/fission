package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;

/** 管理员拒绝尚可拒绝的提现请求时提供的原因。 */
@Data
public class WithdrawalRejectionDto {
    /** 必填原因，最多五百个 Unicode 码点，不允许首尾空白。 */
    private String reason;
}
