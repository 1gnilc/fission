package com.gnilc.fission.deposit.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** Admin 可见的 Deposit Amount Option。 */
@Data
public class DepositAmountOptionVo {
    private Long id;
    private Instant createTime;
    private Instant updateTime;
    @FormatBigDecimal
    private BigDecimal amount;
    @FormatBigDecimal
    private BigDecimal gift;
}
