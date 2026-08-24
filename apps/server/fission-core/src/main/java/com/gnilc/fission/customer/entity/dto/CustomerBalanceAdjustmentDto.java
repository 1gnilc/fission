package com.gnilc.fission.customer.entity.dto;

import lombok.Data;

import java.math.BigDecimal;

/** Admin 调整 Customer 可用余额的输入。 */
@Data
public class CustomerBalanceAdjustmentDto {
    /** 被管理 Customer 的主键。 */
    private Long customerId;

    /** 本次增加或扣减的正数金额。 */
    private BigDecimal amount;
}
