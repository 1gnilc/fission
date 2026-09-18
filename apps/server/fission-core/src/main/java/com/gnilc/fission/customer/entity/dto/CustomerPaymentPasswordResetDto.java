package com.gnilc.fission.customer.entity.dto;

import lombok.Data;

/** 管理员将指定客户支付密码重置为未设置的输入，不接收替代密码。 */
@Data
public class CustomerPaymentPasswordResetDto {
    /** 客户主键，与 RBAC 用户主键不同。 */
    private Long customerId;
}
