package com.gnilc.fission.deposit.entity.vo;

import lombok.Data;

import java.time.Instant;

/** Admin 可见的 Deposit Amount Option。 */
@Data
public class DepositAmountOptionVo {
    private Long id;
    private Instant createTime;
    private Instant updateTime;
    private String amount;
    private String gift;
}
