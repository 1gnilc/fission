package com.gnilc.novum.withdrawal.entity.vo;

import lombok.Data;

import java.util.List;

/** Mobile Withdrawal 一致配置响应。 */
@Data
public class WithdrawalConfigVo {
    private String feeRate;
    private String minAmount;
    private String maxAmount;
    private String processingStart;
    private String processingEnd;
    private List<String> amounts;
}
