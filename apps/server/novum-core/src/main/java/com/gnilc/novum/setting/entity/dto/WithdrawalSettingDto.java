package com.gnilc.novum.setting.entity.dto;

import lombok.Data;

/** Withdrawal Setting 组写入输入。 */
@Data
public class WithdrawalSettingDto {
    private String feeRate;
    private String minAmount;
    private String maxAmount;
    private String processingStart;
    private String processingEnd;
}
