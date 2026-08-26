package com.gnilc.fission.withdrawal.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** Withdrawal Amount Option 输出。 */
@Data
public class WithdrawalAmountOptionVo {
    private Long id;
    private Instant createTime;
    private Instant updateTime;
    @FormatBigDecimal
    private BigDecimal amount;
}
