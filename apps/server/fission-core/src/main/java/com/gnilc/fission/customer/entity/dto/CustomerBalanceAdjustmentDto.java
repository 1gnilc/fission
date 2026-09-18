package com.gnilc.fission.customer.entity.dto;

import lombok.Data;

import java.math.BigDecimal;

/** 管理员奖励或惩罚客户余额的输入，具体增减方向由操作决定。 */
@Data
public class CustomerBalanceAdjustmentDto {
    /** 客户主键，与 RBAC 用户主键不同。 */
    private Long customerId;

    /** 本次奖励或惩罚的正数金额，单位为 NGN、最多两位小数，整数部分最多十七位；方向由调用的业务操作决定。 */
    private BigDecimal amount;
}
