package com.gnilc.fission.deposit.entity.dto;

import lombok.Data;

/** 管理员人工确认充值成功的输入；记录原始金额及确认原因。 */
@Data
public class DepositCompletionDto {
    /** 必填的原始付款金额十进制字符串，单位 NGN，正数、最多十七位整数和六位有效小数；应用时另行计算两位入账金额。 */
    private String providerAmount;
    /** 必填的人工确认原因，最多五百个 Unicode 码点，不允许首尾空白。 */
    private String reason;
}
