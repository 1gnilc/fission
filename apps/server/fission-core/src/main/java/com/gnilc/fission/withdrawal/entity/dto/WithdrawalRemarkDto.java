package com.gnilc.fission.withdrawal.entity.dto;

import lombok.Data;

/** 管理员更新提现内部备注的输入。 */
@Data
public class WithdrawalRemarkDto {
    /** 可选内部备注；{@code null} 清空，非空最多五百个 Unicode 码点且不允许空字符串或首尾空白。 */
    private String remark;
}
