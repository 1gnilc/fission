package com.gnilc.fission.withdrawal.entity.vo;

import lombok.Data;

import java.time.Instant;

/** Withdrawal Amount Option 输出。 */
@Data
public class WithdrawalAmountOptionVo {
    private Long id;
    private Instant createTime;
    private Instant updateTime;
    private String amount;
}
